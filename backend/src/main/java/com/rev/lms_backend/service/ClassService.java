package com.rev.lms_backend.service;

import com.rev.lms_backend.dto.CourseResponse;
import com.rev.lms_backend.dto.request.CreateClassRequest;
import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.model.ClassModel;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.ClassRepository;
import com.rev.lms_backend.repository.UsersRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ClassService {

    private static final List<String> COURSE_THEME = List.of("#0369a1", "#164e63");

    private final ClassRepository classRepository;
    private final UsersRepository usersRepository;

    public ClassService(ClassRepository classRepository, UsersRepository usersRepository) {
        this.classRepository = classRepository;
        this.usersRepository = usersRepository;
    }

    public List<CourseResponse> getEnrolledCourses(String email) {
        Users student = usersRepository.findByEmail(email)
                .filter(user -> user.getRoles() == Roles.STUDENT)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));

        List<ClassModel> classes =
                classRepository.findEnrolledClassesByStudentId(student.getUserId());
        List<Integer> teacherIds = classes.stream()
                .map(ClassModel::getTeacherId)
                .distinct()
                .toList();
        Map<Integer, Users> teachers = usersRepository.findAllById(teacherIds).stream()
                .collect(Collectors.toMap(Users::getUserId, Function.identity()));

        return classes.stream()
                .map(course -> toCourseResponse(course, teachers))
                .toList();
    }

    public List<CourseResponse> getTeachingCourses(String email) {
        Users teacher = usersRepository.findByEmail(email)
                .filter(user -> user.getRoles() == Roles.TEACHER)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));

        List<ClassModel> classes = classRepository.findByTeacherId(teacher.getUserId());
        Map<Integer, Users> teachers = Map.of(teacher.getUserId(), teacher);

        return classes.stream()
                .map(course -> toCourseResponse(course, teachers))
                .toList();
    }

    public CourseResponse createClass(String email, CreateClassRequest request) {
        Users creator = usersRepository.findByEmail(email)
                .filter(user -> user.getRoles() == Roles.TEACHER || user.getRoles() == Roles.ADMIN)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Only teachers and admins can create courses."));

        if (request.endDate().isBefore(request.startDate())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "End date must not be before the start date.");
        }

        ClassModel course = new ClassModel();
        course.setClassName(request.title());
        course.setDescription(request.description());
        course.setClassCategory(request.category());
        course.setLessonCount(request.lessonCount());
        course.setDurationHours(request.durationHours());
        course.setStartDate(request.startDate());
        course.setEndDate(request.endDate());
        course.setTeacherId(creator.getUserId());
        course.setCreatedBy(creator.getUserId());

        ClassModel saved = classRepository.save(course);
        return toCourseResponse(saved, Map.of(creator.getUserId(), creator));
    }

    private CourseResponse toCourseResponse(ClassModel course, Map<Integer, Users> teachers) {
        Users teacher = teachers.get(course.getTeacherId());
        if (teacher == null) {
            throw new IllegalStateException(
                    "Teacher not found for class " + course.getClassId());
        }

        return new CourseResponse(
                course.getClassId(),
                course.getClassName(),
                course.getDescription(),
                course.getClassCategory(),
                teacher.getFirstName() + " " + teacher.getLastName(),
                course.getLessonCount(),
                course.getDurationHours(),
                !course.getEndDate().isBefore(LocalDate.now()),
                course.getStartDate(),
                course.getEndDate(),
                COURSE_THEME);
    }
}
