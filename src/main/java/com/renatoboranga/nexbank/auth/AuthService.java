package com.renatoboranga.nexbank.auth;

import com.renatoboranga.nexbank.shared.error.ConflictException;
import java.util.Locale;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserAccountRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenService tokenService;

    public AuthService(
            UserAccountRepository repository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtTokenService tokenService) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.tokenService = tokenService;
    }

    @Transactional
    public AuthDtos.Response register(AuthDtos.RegisterRequest request) {
        String email = normalize(request.email());
        if (repository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("User e-mail already exists");
        }
        UserAccount account = repository.save(new UserAccount(
                email, passwordEncoder.encode(request.password()), Role.USER));
        return tokenService.issue(account.getId().toString(), account.getRole());
    }

    @Transactional(readOnly = true)
    public AuthDtos.Response login(AuthDtos.LoginRequest request) {
        String email = normalize(request.email());
        authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(email, request.password()));
        UserAccount account = repository.findByEmailIgnoreCase(email).orElseThrow();
        return tokenService.issue(account.getId().toString(), account.getRole());
    }

    private String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
