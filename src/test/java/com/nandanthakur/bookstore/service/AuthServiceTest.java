package com.nandanthakur.bookstore.service;

import com.nandanthakur.bookstore.dto.auth.RegisterRequest;
import com.nandanthakur.bookstore.entity.UserAccount;
import com.nandanthakur.bookstore.exception.EmailAlreadyRegisteredException;
import com.nandanthakur.bookstore.repository.UserAccountRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
@Transactional
class AuthServiceTest {

    private final RegisterRequest request = new RegisterRequest("race@example.com", "test-password");

    @Autowired
    private AuthService authService;

    @MockitoSpyBean
    private UserAccountRepository accounts;

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void rejectsDuplicateWhenAnotherRegistrationWinsAfterThePreCheck(CapturedOutput output) {
        accounts.saveAndFlush(new UserAccount(request.email(), "existing-hash"));
        // Simulate a stale pre-check while exercising the actual H2 constraint.
        doReturn(false).when(accounts).existsByEmail(request.email());

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
        assertThat(output.getAll()).doesNotContain(request.email());
    }

    @Test
    void propagatesOtherUniqueConstraintViolations() {
        var cause = new ConstraintViolationException("Duplicate key", new SQLException(),
                ConstraintViolationException.ConstraintKind.UNIQUE, "uk_user_accounts_email_backup");
        assertRegistrationPropagates(new DataIntegrityViolationException("Insert failed", cause));
    }

    @Test
    void propagatesIntegrityFailuresWithoutConstraintDetails() {
        assertRegistrationPropagates(new DataIntegrityViolationException("Insert failed"));
    }

    private void assertRegistrationPropagates(DataIntegrityViolationException failure) {
        doThrow(failure).when(accounts).saveAndFlush(any(UserAccount.class));

        assertThatThrownBy(() -> authService.register(request)).isSameAs(failure);
    }
}
