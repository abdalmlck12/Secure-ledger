package com.example.transactionledgerbe.service;

import com.example.transactionledgerbe.dto.req.LoginRequest;
import com.example.transactionledgerbe.repository.UserRepository;
import com.example.transactionledgerbe.dto.res.LoginResponse;
import com.example.transactionledgerbe.model.User;
import com.example.transactionledgerbe.security.JwtService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private  String dummyHash;
    @PostConstruct
    void init() {
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }



    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);   

        Optional<User> user = userRepository.findByEmail(email);
        String hash = user.map(User::getPassword).orElse(dummyHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);

        if (user.isEmpty() || !passwordMatches) {
            throw new BadCredentialsException("Invalid email or password");
        }
        return new LoginResponse(jwtService.generate(user.get()), "Bearer", jwtService.expiresInSeconds());
    }
}
