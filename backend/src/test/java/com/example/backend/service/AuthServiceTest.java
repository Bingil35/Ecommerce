package com.example.backend.service;

import com.example.backend.dto.request.LoginRequest;
import com.example.backend.entity.User;
import com.example.backend.entity.UserStatus;
import com.example.backend.exception.InvalidCredentialsException;
import com.example.backend.exception.ShopOwnerRequiredException;
import com.example.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock UserRepository users;
    @Mock PasswordEncoder passwords;
    @Mock JwtService tokens;
    @Mock UserService userService;
    @InjectMocks AuthService service;
    private User user;
    private LoginRequest request;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("buyer@example.com");
        user.setPasswordHash("encoded-password");
        user.setStatus(UserStatus.ACTIVE);
        request = new LoginRequest();
        request.setIdentifier("buyer@example.com");
        request.setPassword("secret");
    }

    @Test
    void rejectsMissingRequestWithoutAccessingDependencies() {
        assertThatThrownBy(() -> service.login(null)).isInstanceOf(InvalidCredentialsException.class);
        verifyNoInteractions(users, passwords, tokens, userService);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void rejectsBlankIdentifier(String identifier) {
        request.setIdentifier(identifier);
        assertThatThrownBy(() -> service.login(request)).isInstanceOf(InvalidCredentialsException.class);
        verifyNoInteractions(users, passwords, tokens, userService);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void rejectsBlankPassword(String password) {
        request.setPassword(password);
        assertThatThrownBy(() -> service.login(request)).isInstanceOf(InvalidCredentialsException.class);
        verifyNoInteractions(users, passwords, tokens, userService);
    }

    @Test
    void rejectsUnknownAccount() {
        assertThatThrownBy(() -> service.login(request)).isInstanceOf(InvalidCredentialsException.class);
        verifyNoInteractions(passwords, tokens, userService);
        verify(users, never()).save(any());
    }

    @Test
    void rejectsWrongPasswordWithoutIssuingTokenOrUpdatingLastLogin() {
        when(users.findByEmailOrPhone(user.getEmail(), user.getEmail())).thenReturn(Optional.of(user));
        assertThatThrownBy(() -> service.login(request)).isInstanceOf(InvalidCredentialsException.class);
        assertThat(user.getLastLoginAt()).isNull();
        verify(users, never()).save(any());
        verifyNoInteractions(tokens, userService);
    }

    @Test
    void rejectsInactiveAccount() {
        validCredentials();
        user.setStatus(UserStatus.INACTIVE);
        assertThatThrownBy(() -> service.login(request)).isInstanceOf(InvalidCredentialsException.class);
        verify(users, never()).save(any());
        verifyNoInteractions(tokens, userService);
    }

    @Test
    void rejectsAccountWithoutRoles() {
        validCredentials();
        when(userService.getRoleNamesByUserId(user.getId())).thenReturn(List.of());
        assertThatThrownBy(() -> service.login(request)).isInstanceOf(InvalidCredentialsException.class);
        verify(users, never()).save(any());
        verifyNoInteractions(tokens);
    }

    @Test
    void sellerLoginRejectsCustomerAndPreservesLastLogin() {
        validCredentials();
        when(userService.getRoleNamesByUserId(user.getId())).thenReturn(List.of("CUSTOMER"));
        var previousLogin = OffsetDateTime.parse("2025-01-01T00:00:00Z");
        user.setLastLoginAt(previousLogin);
        assertThatThrownBy(() -> service.loginAsShopOwner(request)).isInstanceOf(ShopOwnerRequiredException.class);
        assertThat(user.getLastLoginAt()).isEqualTo(previousLogin);
        verify(users, never()).save(any());
        verifyNoInteractions(tokens);
    }

    @Test
    void loginTrimsIdentifierAndReturnsTokenWithUser() {
        validCredentials();
        request.setIdentifier("  buyer@example.com  ");
        when(userService.getRoleNamesByUserId(user.getId())).thenReturn(List.of("CUSTOMER"));
        when(tokens.generateToken(user.getId().toString(), user.getEmail(), "CUSTOMER")).thenReturn("jwt");
        var before = OffsetDateTime.now();

        var result = service.login(request);

        assertThat(result.getAccessToken()).isEqualTo("jwt");
        assertThat(result.getTokenType()).isEqualTo("Bearer");
        assertThat(result.getUser().getId()).isEqualTo(user.getId());
        assertThat(result.getUser().getRoles()).containsExactly("CUSTOMER");
        assertThat(user.getLastLoginAt()).isBetween(before, OffsetDateTime.now());
        verify(users).save(user);
    }

    @Test
    void sellerLoginAcceptsShopOwnerRole() {
        validCredentials();
        when(userService.getRoleNamesByUserId(user.getId())).thenReturn(List.of("SHOP_OWNER"));
        when(tokens.generateToken(user.getId().toString(), user.getEmail(), "SHOP_OWNER")).thenReturn("seller-jwt");
        assertThat(service.loginAsShopOwner(request).getAccessToken()).isEqualTo("seller-jwt");
        verify(users).save(user);
    }

    private void validCredentials() {
        when(users.findByEmailOrPhone(user.getEmail(), user.getEmail())).thenReturn(Optional.of(user));
        when(passwords.matches("secret", "encoded-password")).thenReturn(true);
    }
}
