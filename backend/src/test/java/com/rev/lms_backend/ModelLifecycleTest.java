package com.rev.lms_backend;

import static org.junit.jupiter.api.Assertions.*;

import com.rev.lms_backend.model.ClassModel;
import com.rev.lms_backend.model.Review;
import com.rev.lms_backend.model.ReviewId;
import com.rev.lms_backend.model.Users;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ModelLifecycleTest {
    @Test
    void prePersistInitializesMissingCreationDatesButPreservesExistingDates() {
        LocalDate fixed=LocalDate.of(2026,1,2);
        ClassModel course=new ClassModel();
        Users user=new Users();
        Review review=new Review();
        ReflectionTestUtils.invokeMethod(course,"onCreate");
        ReflectionTestUtils.invokeMethod(user,"onCreate");
        ReflectionTestUtils.invokeMethod(review,"onCreate");
        assertNotNull(course.getCreatedAt());
        assertNotNull(user.getCreatedAt());
        assertNotNull(review.getCreatedAt());

        course.setCreatedAt(fixed);
        user.setCreatedAt(fixed);
        review.setCreatedAt(fixed);
        ReflectionTestUtils.invokeMethod(course,"onCreate");
        ReflectionTestUtils.invokeMethod(user,"onCreate");
        ReflectionTestUtils.invokeMethod(review,"onCreate");
        assertEquals(fixed,course.getCreatedAt());
        assertEquals(fixed,user.getCreatedAt());
        assertEquals(fixed,review.getCreatedAt());
    }

    @Test
    void reviewCompositeIdEqualityDistinguishesInstancesTypesAndBothKeyParts() {
        ReviewId id=new ReviewId(4,9);

        assertEquals(id,id);
        assertEquals(id,new ReviewId(4,9));
        assertNotEquals(id,null);
        assertNotEquals(id,"4/9");
        assertNotEquals(id,new ReviewId(5,9));
        assertNotEquals(id,new ReviewId(4,10));
        assertEquals(id.hashCode(),new ReviewId(4,9).hashCode());
    }
}
