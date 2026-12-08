package com.tushargupta.paypulse.service;

import com.tushargupta.paypulse.domain.entity.User;
import com.tushargupta.paypulse.domain.entity.Wallet;
import com.tushargupta.paypulse.domain.enums.Role;
import com.tushargupta.paypulse.domain.enums.WalletStatus;
import com.tushargupta.paypulse.dto.AuthDtos.AuthResponse;
import com.tushargupta.paypulse.dto.AuthDtos.LoginRequest;
import com.tushargupta.paypulse.dto.AuthDtos.RegisterRequest;
import com.tushargupta.paypulse.dto.AuthDtos.UserProfileResponse;
import com.tushargupta.paypulse.exception.PayPulseException;
import com.tushargupta.paypulse.repository.UserRepository;
import com.tushargupta.paypulse.repository.WalletRepository;
import com.tushargupta.paypulse.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            WalletRepository walletRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new PayPulseException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "Email is already registered");
        }
        if (userRepository.existsByPhone(request.phone().trim())) {
            throw new PayPulseException(HttpStatus.CONFLICT, "PHONE_EXISTS", "Phone number is already registered");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPhone(request.phone().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.USER);
        user = userRepository.save(user);

        // Provision a default INR wallet automatically on registration
        Wallet defaultWallet = new Wallet();
        defaultWallet.setUser(user);
        defaultWallet.setCurrency("INR");
        defaultWallet.setBalance(BigDecimal.ZERO);
        defaultWallet.setStatus(WalletStatus.ACTIVE);
        defaultWallet.setWalletNumber(generateWalletNumber("INR"));
        walletRepository.save(defaultWallet);

        String token = jwtService.generateToken(user.getEmail(), user.getId(), user.getRole().name());
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMs(), toProfile(user));
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, request.password()));
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new PayPulseException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "User not found"));

        String token = jwtService.generateToken(user.getEmail(), user.getId(), user.getRole().name());
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMs(), toProfile(user));
    }

    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new PayPulseException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Authenticated user not found"));
    }

    public static String generateWalletNumber(String currency) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        return "PP-" + currency.toUpperCase() + "-" + suffix;
    }

    public static UserProfileResponse toProfile(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole().name(),
                user.getKycStatus()
        );
    }
}
