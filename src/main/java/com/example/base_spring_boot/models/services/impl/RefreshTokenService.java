package com.example.base_spring_boot.models.services.impl;

import com.example.base_spring_boot.models.dtos.req.TokenRefreshRequest;
import com.example.base_spring_boot.models.dtos.res.TokenRefreshResponse;
import com.example.base_spring_boot.models.entities.RefreshToken;
import com.example.base_spring_boot.models.entities.User;
import com.example.base_spring_boot.models.repositories.IUserRepository;
import com.example.base_spring_boot.models.repositories.RefreshTokenRepository;
import com.example.base_spring_boot.models.services.IRefreshTokenService;
import com.example.base_spring_boot.security.jwt.JwtUtils;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class RefreshTokenService implements IRefreshTokenService {
    private final IUserRepository iUserRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtUtils jwtUtils;

    public RefreshTokenService(IUserRepository iUserRepository, RefreshTokenRepository refreshTokenRepository, JwtUtils jwtUtils) {
        this.iUserRepository = iUserRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtUtils = jwtUtils;
    }

    @Override
    public RefreshToken createRefreshToken(Long userId) {
        User user = iUserRepository.findById(userId).orElseThrow(() -> new RuntimeException("User not found"));
        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .token(UUID.randomUUID().toString())
                .expiryDate(new Date(System.currentTimeMillis() + (7 * 24 * 60 * 60 * 1000)))
                .revoked(false)
                .build();
        return refreshTokenRepository.save(refreshToken);
    }

    @Override
    public Boolean verifyExpiration(RefreshToken token) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(token.getToken()).orElseThrow(() -> new RuntimeException("Token not found"));
        if (refreshToken.getExpiryDate().before(new Date()) || refreshToken.getRevoked()) {
            refreshTokenRepository.delete(refreshToken);
            return false;
        }
        return true;
    }

    public TokenRefreshResponse refreshToken(TokenRefreshRequest request) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(request.getToken()).orElseThrow(() -> new RuntimeException("Token not found"));
        if (!verifyExpiration(refreshToken)) {
            throw new RuntimeException("Refresh token is expired or revoked");
        }
        String accessToken = jwtUtils.generateToken(refreshToken.getUser().getUsername());
        return TokenRefreshResponse.builder()
                .accessToken(accessToken)
                .refreshToken(request.getToken())
                .build();
    }

    public void revokeAllTokens(User user) {
        List<RefreshToken> tokens = refreshTokenRepository.findByUser(user);
        for (RefreshToken token : tokens) {
            token.setRevoked(true);
        }
        refreshTokenRepository.saveAll(tokens);
    }
}
