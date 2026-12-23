package com.nandanthakur.bookstore.service;

import com.nandanthakur.bookstore.dto.auth.LoginRequest;
import com.nandanthakur.bookstore.dto.auth.LoginResponse;
import com.nandanthakur.bookstore.dto.auth.RegisterRequest;
import com.nandanthakur.bookstore.dto.auth.UserResponse;
import com.nandanthakur.bookstore.entity.UserAccount;
import com.nandanthakur.bookstore.exception.EmailAlreadyRegisteredException;
import com.nandanthakur.bookstore.repository.UserAccountRepository;
import com.nandanthakur.bookstore.security.JwtService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(UserAccountRepository userAccountRepository, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager, JwtService jwtService) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userAccountRepository.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }

        UserAccount account = new UserAccount(email, passwordEncoder.encode(request.password()));
        try {
            return toResponse(userAccountRepository.saveAndFlush(account));
        } catch (DataIntegrityViolationException exception) {
            throw new EmailAlreadyRegisteredException();
        }
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                normalizeEmail(request.email()), request.password()));
        UserResponse user = getCurrentUser(authentication.getName());
        return new LoginResponse(jwtService.issueToken(user.email()), user);
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String email) {
        return userAccountRepository.findByEmail(email)
                .map(this::toResponse)
                .orElseThrow(() -> new UsernameNotFoundException("User account not found."));
    }

    private String normalizeEmail(String email) {
        return email.toLowerCase(Locale.ROOT);
    }

    private UserResponse toResponse(UserAccount account) {
        return new UserResponse(account.getId(), account.getEmail());
    }
}
