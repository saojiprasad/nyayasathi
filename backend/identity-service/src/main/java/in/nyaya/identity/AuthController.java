package in.nyaya.identity;

import in.nyaya.common.security.CurrentActor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication")
@Validated
class AuthController {
    private final AuthService auth;
    AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Request a citizen account and enqueue email verification")
    AuthService.RegistrationAccepted register(@Valid @RequestBody RegisterRequest body, HttpServletRequest request) {
        return auth.register(body.email(), body.password(), body.displayName(),
                body.preferredLanguage() == null ? "en-IN" : body.preferredLanguage(), client(request));
    }

    @PostMapping("/verify-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Activate a pending account with its single-use email token")
    void verifyEmail(@Valid @RequestBody VerificationRequest body, HttpServletRequest request) {
        auth.verifyEmail(body.token(), client(request));
    }

    @PostMapping("/resend-verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Request a replacement verification after password proof and cooldown")
    AuthService.RegistrationAccepted resend(@Valid @RequestBody ResendRequest body, HttpServletRequest request) {
        return auth.resendVerification(body.email(), body.password(), client(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate with password and, when enabled, a TOTP code")
    AuthService.Tokens login(@Valid @RequestBody LoginRequest body, HttpServletRequest request) {
        return auth.login(body.email(), body.password(), body.totpCode(), client(request));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate a single-use refresh session")
    AuthService.Tokens refresh(@Valid @RequestBody TokenRequest body, HttpServletRequest request) {
        return auth.refresh(body.refreshToken(), client(request));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@Valid @RequestBody TokenRequest body, Authentication authentication, HttpServletRequest request) {
        auth.logout(body.refreshToken(), CurrentActor.from(authentication).userId(), client(request));
    }

    @PostMapping("/mfa/totp/setup")
    AuthService.TotpSetup setupTotp(Authentication authentication) {
        return auth.beginTotp(CurrentActor.from(authentication).userId());
    }

    @PostMapping("/mfa/totp/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirmTotp(@Valid @RequestBody TotpRequest body, Authentication authentication) {
        auth.confirmTotp(CurrentActor.from(authentication).userId(), body.code());
    }

    private static AuthService.ClientInfo client(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        String ip = forwarded == null ? request.getRemoteAddr() : forwarded.split(",", 2)[0].trim();
        return new AuthService.ClientInfo(ip, request.getHeader("User-Agent"));
    }

    record RegisterRequest(@NotBlank @Email @Size(max=320) String email,
                           @NotBlank @Size(min=12,max=128) String password,
                           @NotBlank @Size(max=160) String displayName,
                           @Pattern(regexp="[a-z]{2}(-[A-Z]{2})?") String preferredLanguage) {}
    record LoginRequest(@NotBlank @Email String email, @NotBlank String password,
                        @Pattern(regexp="[0-9]{6}") String totpCode) {}
    record TokenRequest(@NotBlank @Size(max=200) String refreshToken) {}
    record VerificationRequest(@NotBlank @Size(max=200) String token) {}
    record ResendRequest(@NotBlank @Email String email, @NotBlank String password) {}
    record TotpRequest(@NotBlank @Pattern(regexp="[0-9]{6}") String code) {}
}

@RestController
@RequestMapping("/api/v1/sessions")
@Tag(name = "Sessions")
class SessionController {
    private final AuthService auth;
    SessionController(AuthService auth) { this.auth = auth; }

    @GetMapping
    List<AuthRepository.SessionView> sessions(Authentication authentication) {
        return auth.sessions(CurrentActor.from(authentication).userId());
    }

    @DeleteMapping("/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revoke(@PathVariable UUID sessionId, Authentication authentication) {
        auth.revokeSession(CurrentActor.from(authentication).userId(), sessionId);
    }
}

@RestController
@Profile("dev")
@RequestMapping("/api/v1/auth")
@Tag(name = "Development authentication")
class DevAuthController {
    private final AuthService auth;
    DevAuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/dev-verification-token")
    @Operation(summary = "Retrieve a token only in the dev profile with the configured key")
    AuthService.DevVerificationToken verificationToken(
            @RequestHeader("X-Dev-Verification-Key") String key,
            @Valid @RequestBody DevVerificationRequest body) {
        return auth.devVerificationToken(body.email(), key);
    }

    record DevVerificationRequest(@NotBlank @Email String email) {}
}
