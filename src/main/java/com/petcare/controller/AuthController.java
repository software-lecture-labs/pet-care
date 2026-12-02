package com.petcare.controller;

import com.petcare.entity.User;
import com.petcare.service.AuthService;
import com.petcare.service.LoginAttemptService;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.PUT;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;

@Path("/auth")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AuthController {

    private final AuthService authService;
    private final LoginAttemptService loginAttemptService;

    @Inject
    public AuthController(
            AuthService authService,
            LoginAttemptService loginAttemptService
    ) {
        this.authService = authService;
        this.loginAttemptService = loginAttemptService;
    }

    protected AuthController() {
        this.authService = null;
        this.loginAttemptService = null;
    }

    @POST
    @Path("/register")
    public Response register(@Valid @NotNull RegisterRequest request) {

        if (request == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("message", "Kayıt bilgileri eksik."))
                    .build();
        }

        try {
            User user = authService.register(
                    request.firstName(),
                    request.lastName(),
                    request.email(),
                    request.password()
            );

            // Şifre hash'ini API yanıtında göndermiyoruz.
            return Response.status(Response.Status.CREATED)
                    .entity(Map.of(
                            "message", "Hesabınız başarıyla oluşturuldu.",
                            "userId", user.getId()
                    ))
                    .build();

        } catch (IllegalArgumentException exception) {

            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("message", exception.getMessage()))
                    .build();
        }
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 50) String firstName,
            @NotBlank @Size(max = 50) String lastName,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 128) String password
    ) {
    }

    // Kullanıcı giriş işlemi
    @POST
    @Path("/login")
    public Response login(
            LoginRequest request,
            @Context HttpServletRequest httpRequest
    ) {

        if (request == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of(
                            "message", "Giriş bilgileri eksik."
                    ))
                    .build();
        }

        String email = request.email();

        // Önce giriş sınırını kontrol et
        if (loginAttemptService.isBlocked(email)) {
            return Response.status(429)
                    .entity(Map.of(
                            "message",
                            "Çok fazla başarısız giriş denemesi. Lütfen daha sonra tekrar deneyin."
                    ))
                    .build();
        }

        try {
            // Kullanıcı bilgilerini doğrula
            User user = authService.login(
                    email,
                    request.password()
            );

            // Başarılı girişte sayacı sıfırla
            loginAttemptService.resetAttempts(email);

            // Önceki oturumu geçersiz kıl
            HttpSession oldSession = httpRequest.getSession(false);

            if (oldSession != null) {
                oldSession.invalidate();
            }

            // Yeni oturum oluştur
            HttpSession session = httpRequest.getSession(true);

            session.setAttribute("userId", user.getId());
            // Oturuma özel güvenli CSRF token oluştur.
            String csrfToken = generateCsrfToken();

            session.setAttribute("csrfToken", csrfToken);

            return Response.ok(Map.of(
                    "message", "Giriş başarılı.",
                    "userId", user.getId(),
                    "firstName", user.getFirstName(),
                    "csrfToken", csrfToken
            )).build();

        } catch (IllegalArgumentException exception) {

            // Başarısız giriş denemesini kaydet
            loginAttemptService.recordFailedAttempt(email);

            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(Map.of(
                            "message", exception.getMessage()
                    ))
                    .build();
        }
    }

    // Giriş formundan gelen bilgiler
    public record LoginRequest(
            String email,
            String password
    ) {
    }

    // Giriş yapan kullanıcının bilgilerini getirir
    @GET
    @Path("/me")
    public Response me(@Context HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null || !(session.getAttribute("userId") instanceof Long userId)) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(Map.of("message", "Lütfen giriş yapın."))
                    .build();
        }
        String csrfToken = (String) session.getAttribute("csrfToken");

        if (csrfToken == null) {
            csrfToken = generateCsrfToken();
            session.setAttribute("csrfToken", csrfToken);
        }

        final String responseCsrfToken = csrfToken;

        return authService.currentUser(userId)
                .map(user -> Response.ok(Map.of(
                        "userId", user.getId(),
                        "firstName", user.getFirstName(),
                        "lastName", user.getLastName(),
                        "email", user.getEmail(),
                        "csrfToken", responseCsrfToken
                )).build())
                .orElseGet(() -> Response.status(Response.Status.UNAUTHORIZED)
                        .entity(Map.of("message", "Kullanıcı bulunamadı."))
                        .build());
    }
    // ========================================
// ÇIKIŞ YAPMA
// ========================================

    // Hesap silme isteğinde gönderilecek bilgiler.
    public record DeleteAccountRequest(
            @NotBlank String password
    ) {
    }

    @PUT
    @Path("/change-password")
    public Response changePassword(
            @Valid @NotNull ChangePasswordRequest passwordRequest,
            @HeaderParam("X-CSRF-Token") String csrfToken,
            @Context HttpServletRequest request
    ) {

        HttpSession session = request.getSession(false);

        if (session == null
                || !(session.getAttribute("userId") instanceof Long userId)) {

            return Response.status(401)
                    .entity(Map.of("message", "Lütfen giriş yapın."))
                    .build();
        }

        Object token = session.getAttribute("csrfToken");

        if (!(token instanceof String sessionToken)
                || csrfToken == null
                || !MessageDigest.isEqual(
                sessionToken.getBytes(StandardCharsets.UTF_8),
                csrfToken.getBytes(StandardCharsets.UTF_8)
        )) {

            return Response.status(403)
                    .entity(Map.of("message", "Geçersiz CSRF token."))
                    .build();
        }

        if (passwordRequest == null
                || passwordRequest.currentPassword() == null
                || passwordRequest.currentPassword().isBlank()
                || passwordRequest.currentPassword().length() > 128
                || passwordRequest.newPassword() == null
                || passwordRequest.newPassword().isBlank()
                || passwordRequest.newPassword().length() < 8
                || passwordRequest.newPassword().length() > 128) {

            return Response.status(400)
                    .entity(Map.of("message", "Şifre bilgileri geçersiz."))
                    .build();
        }

        if (passwordRequest.currentPassword()
                .equals(passwordRequest.newPassword())) {

            return Response.status(400)
                    .entity(Map.of(
                            "message",
                            "Yeni şifre mevcut şifreden farklı olmalıdır."
                    ))
                    .build();
        }

        var currentUser = authService.currentUser(userId);

        if (currentUser.isEmpty()) {
            session.invalidate();

            return Response.status(401)
                    .entity(Map.of("message", "Kullanıcı bulunamadı."))
                    .build();
        }

        String email = currentUser.get().getEmail();

        if (loginAttemptService.isBlocked(email)) {
            return Response.status(429)
                    .entity(Map.of(
                            "message",
                            "Çok fazla başarısız deneme. Daha sonra tekrar deneyin."
                    ))
                    .build();
        }

        try {

            authService.changePassword(
                    userId,
                    passwordRequest.currentPassword(),
                    passwordRequest.newPassword()
            );

        } catch (IllegalArgumentException exception) {

            loginAttemptService.recordFailedAttempt(email);

            return Response.status(403)
                    .entity(Map.of("message", exception.getMessage()))
                    .build();
        }

        session.invalidate();

        return Response.ok(Map.of(
                "message",
                "Şifreniz başarıyla değiştirildi. Lütfen tekrar giriş yapın."
        )).build();
    }

    @PUT
    @Path("/change-email")
    public Response changeEmail(
            @Valid @NotNull ChangeEmailRequest emailRequest,
            @HeaderParam("X-CSRF-Token") String csrfToken,
            @Context HttpServletRequest request
    ) {

        HttpSession session = request.getSession(false);

        if (session == null
                || !(session.getAttribute("userId") instanceof Long userId)) {

            return Response.status(401)
                    .entity(Map.of("message", "Lütfen giriş yapın."))
                    .build();
        }

        Object token = session.getAttribute("csrfToken");

        if (!(token instanceof String sessionToken)
                || csrfToken == null
                || !MessageDigest.isEqual(
                sessionToken.getBytes(StandardCharsets.UTF_8),
                csrfToken.getBytes(StandardCharsets.UTF_8)
        )) {

            return Response.status(403)
                    .entity(Map.of("message", "Geçersiz CSRF token."))
                    .build();
        }

        if (emailRequest == null
                || emailRequest.currentPassword() == null
                || emailRequest.currentPassword().isBlank()
                || emailRequest.currentPassword().length() > 128
                || emailRequest.newEmail() == null
                || emailRequest.newEmail().isBlank()
                || emailRequest.newEmail().length() > 254) {

            return Response.status(400)
                    .entity(Map.of("message", "E-posta bilgileri geçersiz."))
                    .build();
        }

        var currentUser = authService.currentUser(userId);

        if (currentUser.isEmpty()) {

            session.invalidate();

            return Response.status(401)
                    .entity(Map.of("message", "Kullanıcı bulunamadı."))
                    .build();
        }

        String currentEmail = currentUser.get().getEmail();

        if (loginAttemptService.isBlocked(currentEmail)) {

            return Response.status(429)
                    .entity(Map.of(
                            "message",
                            "Çok fazla başarısız deneme. Daha sonra tekrar deneyin."
                    ))
                    .build();
        }

        try {

            authService.changeEmail(
                    userId,
                    emailRequest.currentPassword(),
                    emailRequest.newEmail()
            );

        } catch (IllegalArgumentException exception) {

            if ("Mevcut şifre hatalı.".equals(exception.getMessage())) {

                loginAttemptService.recordFailedAttempt(currentEmail);

                return Response.status(403)
                        .entity(Map.of("message", exception.getMessage()))
                        .build();
            }

            return Response.status(400)
                    .entity(Map.of("message", exception.getMessage()))
                    .build();
        }

        session.invalidate();

        return Response.ok(Map.of(
                "message",
                "E-posta adresiniz başarıyla değiştirildi. Lütfen tekrar giriş yapın."
        )).build();
    }

    // Kullanıcının hesabını güvenli şekilde siler.
    @POST
    @Path("/delete-account")
    public Response deleteAccount(
            @Valid @NotNull DeleteAccountRequest deleteRequest,
            @HeaderParam("X-CSRF-Token") String requestToken,
            @Context HttpServletRequest request
    ) {

        HttpSession session = request.getSession(false);

        // Oturum kontrolü.
        if (session == null ||
                !(session.getAttribute("userId") instanceof Long userId)) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(Map.of("message", "Lütfen giriş yapın."))
                    .build();
        }

        // CSRF token kontrolü.
        String sessionToken = (String) session.getAttribute("csrfToken");

        if (sessionToken == null || requestToken == null ||
                !MessageDigest.isEqual(
                        sessionToken.getBytes(StandardCharsets.UTF_8),
                        requestToken.getBytes(StandardCharsets.UTF_8)
                )) {
            return Response.status(Response.Status.FORBIDDEN)
                    .entity(Map.of("message", "Geçersiz CSRF token."))
                    .build();
        }

        if (deleteRequest == null ||
                deleteRequest.password() == null ||
                deleteRequest.password().isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("message", "Şifrenizi girin."))
                    .build();
        }


        // Kullanıcıyı bul.
        User user = authService.currentUser(userId).orElse(null);
        if (user == null) {
            session.invalidate();

            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(Map.of(
                            "message",
                            "Oturum geçersiz. Lütfen tekrar giriş yapın."
                    ))
                    .build();
        }

        // Hesap silme işleminde başarısız şifre denemelerini sınırla.
        String email = user.getEmail();

        if (loginAttemptService.isBlocked(email)) {
            return Response.status(429)
                    .entity(Map.of(
                            "message",
                            "Çok fazla başarısız deneme. Lütfen daha sonra tekrar deneyin."
                    ))
                    .build();
        }
        // Mevcut şifreyi doğrula.
        try {
            authService.login(email, deleteRequest.password());
        } catch (IllegalArgumentException exception) {
            loginAttemptService.recordFailedAttempt(email);

            return Response.status(Response.Status.FORBIDDEN)
                    .entity(Map.of("message", "Şifreniz hatalı."))
                    .build();
        }

        // Hesabı ve fotoğrafları sil.
        authService.deleteAccount(userId);

        // Silme başarılıysa oturumu kapat.
        session.invalidate();

        return Response.ok(Map.of(
                "message", "Hesabınız başarıyla silindi."
        )).build();


    }

    @POST
    @Path("/logout")
    public Response logout(@Context HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }

        return Response.ok(Map.of(
                "message", "Başarıyla çıkış yapıldı."
        )).build();
    }

    // Güvenli CSRF token oluşturur.
    private String generateCsrfToken() {
        byte[] csrfBytes = new byte[32];
        new java.security.SecureRandom().nextBytes(csrfBytes);

        return java.util.Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(csrfBytes);
    }
    public record ChangePasswordRequest(

            @NotBlank
            @Size(max = 128)
            String currentPassword,

            @NotBlank
            @Size(min = 8, max = 128)
            String newPassword

    ) {
    }

    public record ChangeEmailRequest(

            @NotBlank
            @Size(max = 128)
            String currentPassword,

            @NotBlank
            @Email
            @Size(max = 254)
            String newEmail

    ) {
    }

}