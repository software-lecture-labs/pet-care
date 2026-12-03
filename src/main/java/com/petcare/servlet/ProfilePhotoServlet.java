package com.petcare.servlet;

import com.petcare.service.SettingsService;

import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

@WebServlet("/api/settings/profile-photo")
@MultipartConfig(
        maxFileSize = 5L * 1024 * 1024,
        maxRequestSize = 6L * 1024 * 1024
)
public class ProfilePhotoServlet extends HttpServlet {

    @Inject
    private SettingsService settingsService;

    // Profil fotoğrafı yükleme ve değiştirme
    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        prepareResponse(response);

        Long userId = getUserId(request);

        if (userId == null) {
            sendMessage(response, 401, "Lütfen giriş yapın.");
            return;
        }

        if (!isValidCsrfToken(request)) {
            sendMessage(response, 403, "Geçersiz CSRF token.");
            return;
        }

        String contentType = request.getContentType();

        if (contentType == null
                || !contentType.toLowerCase(Locale.ROOT)
                .startsWith("multipart/form-data;")) {

            sendMessage(response, 415,
                    "Fotoğraf multipart/form-data formatında gönderilmelidir.");
            return;
        }

        Part photo;

        try {
            photo = request.getPart("photo");

        } catch (IllegalStateException exception) {

            sendMessage(response, 413,
                    "Fotoğraf en fazla 5 MB olabilir.");
            return;

        } catch (Exception exception) {

            sendMessage(response, 400,
                    "Fotoğraf isteği geçersiz.");
            return;
        }

        if (photo == null || photo.getSize() == 0) {

            sendMessage(response, 400,
                    "Lütfen bir fotoğraf seçin.");
            return;
        }

        String photoType = photo.getContentType();

        if (photoType == null
                || !(photoType.equalsIgnoreCase("image/jpeg")
                || photoType.equalsIgnoreCase("image/png"))) {

            sendMessage(response, 400,
                    "Yalnızca JPEG veya PNG yükleyebilirsiniz.");
            return;
        }

        try {

            settingsService.uploadProfilePhoto(
                    userId,
                    photo.getInputStream()
            );

            sendMessage(response, 200,
                    "Profil fotoğrafı başarıyla güncellendi.");

        } catch (IllegalArgumentException exception) {

            sendMessage(response, 400, exception.getMessage());

        } catch (Exception exception) {

            getServletContext().log(
                    "Profil fotoğrafı yükleme hatası",
                    exception
            );

            sendMessage(response, 500,
                    "Profil fotoğrafı yüklenirken hata oluştu.");
        }
    }

    // Profil fotoğrafını görüntüleme
    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        prepareResponse(response);

        Long userId = getUserId(request);

        if (userId == null) {
            sendMessage(response, 401, "Lütfen giriş yapın.");
            return;
        }

        try {

            var photo = settingsService.getProfilePhoto(userId);

            response.setStatus(200);
            response.setContentType(photo.contentType());
            response.setContentLength(photo.photoBytes().length);

            response.getOutputStream().write(photo.photoBytes());

        } catch (NoSuchFileException exception) {

            sendMessage(response, 404,
                    "Profil fotoğrafı bulunamadı.");

        } catch (IllegalArgumentException exception) {

            sendMessage(response, 400,
                    "Profil fotoğrafı görüntülenemedi.");

        } catch (Exception exception) {

            getServletContext().log(
                    "Profil fotoğrafı görüntüleme hatası",
                    exception
            );

            sendMessage(response, 500,
                    "Profil fotoğrafı görüntülenirken hata oluştu.");
        }
    }

    // Profil fotoğrafını kaldırma
    @Override
    protected void doDelete(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        prepareResponse(response);

        Long userId = getUserId(request);

        if (userId == null) {
            sendMessage(response, 401, "Lütfen giriş yapın.");
            return;
        }

        if (!isValidCsrfToken(request)) {
            sendMessage(response, 403, "Geçersiz CSRF token.");
            return;
        }

        try {

            settingsService.deleteProfilePhoto(userId);

            sendMessage(response, 200,
                    "Profil fotoğrafı kaldırıldı.");

        } catch (IllegalArgumentException exception) {

            sendMessage(response, 400, exception.getMessage());

        } catch (Exception exception) {

            getServletContext().log(
                    "Profil fotoğrafı silme hatası",
                    exception
            );

            sendMessage(response, 500,
                    "Profil fotoğrafı silinirken hata oluştu.");
        }
    }

    // Oturumdaki kullanıcı kimliğini alır.
    private Long getUserId(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return null;
        }

        Object userId = session.getAttribute("userId");

        return userId instanceof Long id ? id : null;
    }

    // CSRF token doğrulaması
    private boolean isValidCsrfToken(
            HttpServletRequest request
    ) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return false;
        }

        Object token = session.getAttribute("csrfToken");

        String receivedToken =
                request.getHeader("X-CSRF-Token");

        if (!(token instanceof String expectedToken)
                || receivedToken == null) {
            return false;
        }

        return MessageDigest.isEqual(
                expectedToken.getBytes(StandardCharsets.UTF_8),
                receivedToken.getBytes(StandardCharsets.UTF_8)
        );
    }

    // Tarayıcıda özel fotoğrafların önbelleğe alınmasını önler.
    private void prepareResponse(
            HttpServletResponse response
    ) {

        response.setHeader(
                "Cache-Control", "private, no-store"
        );

        response.setHeader(
                "X-Content-Type-Options", "nosniff"
        );
    }

    // Güvenli JSON yanıtı oluşturur.
    private void sendMessage(
            HttpServletResponse response,
            int status,
            String message
    ) throws IOException {

        if (response.isCommitted()) {
            return;
        }

        response.resetBuffer();
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");

        response.getWriter().write(
                Json.createObjectBuilder()
                        .add("message", message == null
                                ? "İşlem gerçekleştirilemedi."
                                : message)
                        .build()
                        .toString()
        );
    }
}