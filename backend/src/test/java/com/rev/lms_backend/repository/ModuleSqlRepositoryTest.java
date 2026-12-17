/** Runs the read queries against H2 in MySQL mode to check scope and ordering. */
package com.rev.lms_backend.repository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class ModuleSqlRepositoryTest {
    JdbcTemplate jdbc; ModuleSqlRepository repository;
    String m1=UUID.randomUUID().toString(), m2=UUID.randomUUID().toString(), other=UUID.randomUUID().toString();
    String lessonId=UUID.randomUUID().toString(), otherLesson=UUID.randomUUID().toString();
    String firstItem=UUID.randomUUID().toString(), secondItem=UUID.randomUUID().toString();
    @BeforeEach void setup() {
        jdbc=new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa",""));
        repository=new ModuleSqlRepository(jdbc);
        jdbc.execute("CREATE TABLE course_modules(module_id VARCHAR(36),class_id INT,name VARCHAR(255),position INT,created_by INT)");
        jdbc.execute("CREATE TABLE module_items(item_id VARCHAR(36),class_id INT,module_id VARCHAR(36),kind VARCHAR(20),lesson_id VARCHAR(36),assessment_id INT,position INT)");
        jdbc.execute("CREATE TABLE assessments(assessment_id INT,class_id INT,name VARCHAR(255),module_id VARCHAR(100),deleted_at TIMESTAMP)");
        jdbc.execute("CREATE TABLE classes(class_id INT PRIMARY KEY,lesson_count INT)");
        jdbc.update("INSERT INTO classes VALUES(2,1),(3,1)");
        jdbc.update("INSERT INTO course_modules(module_id,class_id,name,position) VALUES(?,2,'Second',1),(?,2,'First',0),(?,3,'Other',0)",m2,m1,other);
        jdbc.update("INSERT INTO assessments(assessment_id,class_id,name) VALUES(7,2,'Quiz'),(8,3,'Other course quiz')");
        jdbc.update("INSERT INTO module_items VALUES(?,2,?,'ASSESSMENT',NULL,7,1)",secondItem,m1);
        jdbc.update("INSERT INTO module_items VALUES(?,2,?,'LESSON',?,NULL,0)",firstItem,m1,lessonId);
        jdbc.update("INSERT INTO module_items VALUES(?,3,?,'LESSON',?,NULL,0)",UUID.randomUUID().toString(),other,otherLesson);
    }
    @Test void modulesAreScopedAndOrdered() {
        var result=repository.findModules(2);assertEquals(2,result.size());assertEquals("First",result.getFirst().name());assertEquals("Second",result.get(1).name());
    }
    @Test void itemOrderAndMatchingAssessmentTitleAreRead() {
        var result=repository.findItems(2);assertEquals(2,result.size());assertEquals(firstItem,result.getFirst().id());assertNull(result.getFirst().assessmentId());
        assertEquals("Quiz",result.get(1).title());assertEquals(7,result.get(1).assessmentId());
    }
    @Test void lessonCannotBeResolvedThroughAnotherCourse() {
        assertEquals(m1,repository.findLessonModule(2,lessonId).orElseThrow());
        assertTrue(repository.findLessonModule(3,lessonId).isEmpty());
    }
    @Test void mismatchedAssessmentCourseDoesNotExposeItsTitle() {
        jdbc.update("INSERT INTO module_items VALUES(?,2,?,'ASSESSMENT',NULL,8,2)",UUID.randomUUID().toString(),m1);
        assertNull(repository.findItems(2).get(2).title());
    }

    @Test void moduleContextQueriesAreScopedToTheCourse() {
        assertEquals("First",repository.findLessonModuleSummary(2,lessonId).orElseThrow().name());
        assertTrue(repository.findLessonModuleSummary(3,lessonId).isEmpty());
        assertTrue(repository.findModule(3,m1).isEmpty());repository.lockCourse(2);
        assertThrows(org.springframework.web.server.ResponseStatusException.class,()->repository.lockCourse(100));
    }
    @Test void moduleCreationRenameAndReorderingKeepReferenceIds() {
        String id=UUID.randomUUID().toString();repository.insertModule(2,id,"Same name",1);
        assertEquals(2,repository.findModule(2,id).orElseThrow().position());
        repository.renameModule(2,id,"Renamed");repository.setModuleOrder(2,java.util.List.of(id,m2,m1));
        assertEquals(id,repository.findModules(2).getFirst().id());assertEquals("Renamed",repository.findModules(2).getFirst().name());
        assertEquals(m1,repository.findLessonModule(2,lessonId).orElseThrow());
    }

    @Test void lessonInsertionLocksItsModuleAndRecountsCourseLessons() {
        repository.lockModule(2,m1);
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> repository.lockModule(2,other));

        String addedLesson=UUID.randomUUID().toString();
        repository.insertLesson(2,m1,addedLesson);

        assertEquals(m1,repository.findLessonModule(2,addedLesson).orElseThrow());
        assertEquals(2,jdbc.queryForObject(
                "SELECT lesson_count FROM classes WHERE class_id=2",Integer.class));
        assertEquals(2,jdbc.queryForObject(
                "SELECT position FROM module_items WHERE lesson_id=?",Integer.class,addedLesson));
    }

    @Test void emptyModuleDeletionAndContentChecksRespectAssessmentArchiveState() {
        assertFalse(repository.hasModuleContent(2,m2));
        repository.deleteEmptyModule(2,m2);
        assertTrue(repository.findModule(2,m2).isEmpty());
        assertTrue(repository.hasModuleContent(2,m1));

        jdbc.update("UPDATE assessments SET module_id=?,deleted_at=CURRENT_TIMESTAMP WHERE assessment_id=7",m2);
        assertFalse(repository.hasModuleContent(2,m2));
    }
    @Test void assignmentMetadataProtectsAnOtherwiseUnregisteredModule() {
        assertFalse(repository.hasModuleContent(2,m2));
        jdbc.update("UPDATE assessments SET module_id=? WHERE assessment_id=7",m2);
        assertTrue(repository.hasModuleContent(2,m2));
    }
    @Test void movingAndDeletingLessonReferencesPreservesOtherCourseAndAssessmentRows() {
        repository.moveLesson(2,lessonId,m2);assertEquals(m2,repository.findLessonModule(2,lessonId).orElseThrow());
        repository.setItemOrder(2,m1,java.util.List.of(secondItem));
        assertEquals(0,repository.findItems(2).stream().filter(i->i.id().equals(secondItem)).findFirst().orElseThrow().position());
        repository.deleteLessonReference(2,lessonId);assertTrue(repository.findLessonModule(2,lessonId).isEmpty());
        assertEquals(0,jdbc.queryForObject("SELECT lesson_count FROM classes WHERE class_id=2",Integer.class));
        assertEquals(1,repository.findItems(2).size());assertEquals(1,repository.findItems(3).size());
    }
}
