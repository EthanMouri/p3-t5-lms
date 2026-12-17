/** Checks that public signup cannot grant administrator permissions. */
package com.rev.lms_backend.service;
import com.rev.lms_backend.dto.request.RegisterRequest;
import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.UsersRepository;
import com.rev.lms_backend.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
class AuthRegistrationRoleTest {
    private final PasswordEncoder encoder=mock(PasswordEncoder.class);
    private final UsersRepository users=mock(UsersRepository.class);
    private final JwtService jwt=mock(JwtService.class);
    private final AuthService auth=new AuthService(encoder,users,jwt);
    private RegisterRequest request(Roles role){return new RegisterRequest("Demo","User","demo@example.com","LocalTest1!",role);}
    @Test void publicAdminSignupIsRejectedBeforeHashingOrSaving(){
        var error=assertThrows(ResponseStatusException.class,()->auth.register(request(Roles.ADMIN)));
        assertEquals(HttpStatus.FORBIDDEN,error.getStatusCode());verifyNoInteractions(encoder,users,jwt);
    }
    @Test void studentSignupStillWorks(){assertOrdinarySignup(Roles.STUDENT);}
    @Test void teacherSignupStillWorks(){assertOrdinarySignup(Roles.TEACHER);}
    private void assertOrdinarySignup(Roles role){
        when(encoder.encode("LocalTest1!")).thenReturn("example-password-hash");
        when(users.save(any(Users.class))).thenAnswer(call->{Users user=call.getArgument(0);user.setUserId(7);return user;});
        var result=auth.register(request(role));assertEquals(role.name(),result.role());verify(users).save(any(Users.class));
    }
}
