package com.petcare.servlet;

import com.petcare.service.SettingsService;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;
import jakarta.servlet.ServletConfig;
import jakarta.servlet.ServletContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.nio.file.NoSuchFileException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProfilePhotoServletTest {

    private ProfilePhotoServlet servlet;
    private SettingsService settingsService;

    private HttpServletRequest request;
    private HttpServletResponse response;
    private HttpSession session;

    private StringWriter responseBody;

    @BeforeEach
    void setUp() throws Exception {

        servlet = new ProfilePhotoServlet();
        ServletConfig servletConfig = mock(ServletConfig.class);
        ServletContext servletContext = mock(ServletContext.class);

        when(servletConfig.getServletContext())
                .thenReturn(servletContext);

        servlet.init(servletConfig);

        settingsService = mock(SettingsService.class);

        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        session = mock(HttpSession.class);

        Field field = ProfilePhotoServlet.class
                .getDeclaredField("settingsService");

        field.setAccessible(true);
        field.set(servlet, settingsService);

        responseBody = new StringWriter();

        when(response.getWriter())
                .thenReturn(new PrintWriter(responseBody));
    }

    private void login() {

        when(request.getSession(false))
                .thenReturn(session);

        when(session.getAttribute("userId"))
                .thenReturn(1L);

        when(session.getAttribute("csrfToken"))
                .thenReturn("valid-token");

        when(request.getHeader("X-CSRF-Token"))
                .thenReturn("valid-token");
    }

    @Test
    void oturumOlmadanFotografYuklenememeli()
            throws Exception {

        servlet.doPost(request, response);

        verify(response).setStatus(401);
        verifyNoInteractions(settingsService);
    }

    @Test
    void oturumOlmadanFotografGoruntulenememeli()
            throws Exception {

        servlet.doGet(request, response);

        verify(response).setStatus(401);
        verifyNoInteractions(settingsService);
    }

    @Test
    void oturumOlmadanFotografSilinememeli()
            throws Exception {

        servlet.doDelete(request, response);

        verify(response).setStatus(401);
        verifyNoInteractions(settingsService);
    }

    @Test
    void gecersizCsrfIleFotografYuklenememeli()
            throws Exception {

        login();

        when(request.getHeader("X-CSRF-Token"))
                .thenReturn("invalid-token");

        servlet.doPost(request, response);

        verify(response).setStatus(403);
        verifyNoInteractions(settingsService);
    }

    @Test
    void gecersizCsrfIleFotografSilinememeli()
            throws Exception {

        login();

        when(request.getHeader("X-CSRF-Token"))
                .thenReturn("invalid-token");

        servlet.doDelete(request, response);

        verify(response).setStatus(403);
        verifyNoInteractions(settingsService);
    }

    @Test
    void multipartOlmayanIstekReddedilmeli()
            throws Exception {

        login();

        when(request.getContentType())
                .thenReturn("application/json");

        servlet.doPost(request, response);

        verify(response).setStatus(415);
        verifyNoInteractions(settingsService);
    }

    @Test
    void fotografSecilmediyseHataDonmeli()
            throws Exception {

        login();

        when(request.getContentType())
                .thenReturn("multipart/form-data; boundary=test");

        when(request.getPart("photo"))
                .thenReturn(null);

        servlet.doPost(request, response);

        verify(response).setStatus(400);
        verifyNoInteractions(settingsService);
    }

    @Test
    void buyukDosyaReddedilmeli()
            throws Exception {

        login();

        when(request.getContentType())
                .thenReturn("multipart/form-data; boundary=test");

        when(request.getPart("photo"))
                .thenThrow(new IllegalStateException());

        servlet.doPost(request, response);

        verify(response).setStatus(413);
        verifyNoInteractions(settingsService);
    }

    @Test
    void desteklenmeyenDosyaTuruReddedilmeli()
            throws Exception {

        login();

        Part photo = mock(Part.class);

        when(request.getContentType())
                .thenReturn("multipart/form-data; boundary=test");

        when(request.getPart("photo"))
                .thenReturn(photo);

        when(photo.getSize()).thenReturn(100L);

        when(photo.getContentType())
                .thenReturn("image/gif");

        servlet.doPost(request, response);

        verify(response).setStatus(400);
        verifyNoInteractions(settingsService);
    }

    @Test
    void gecerliFotografYuklenebilmeli()
            throws Exception {

        login();

        Part photo = mock(Part.class);

        var input = new ByteArrayInputStream(
                new byte[]{1, 2, 3}
        );

        when(request.getContentType())
                .thenReturn("multipart/form-data; boundary=test");

        when(request.getPart("photo"))
                .thenReturn(photo);

        when(photo.getSize()).thenReturn(3L);

        when(photo.getContentType())
                .thenReturn("image/png");

        when(photo.getInputStream())
                .thenReturn(input);

        servlet.doPost(request, response);

        verify(settingsService)
                .uploadProfilePhoto(1L, input);

        verify(response).setStatus(200);

        assertTrue(responseBody.toString()
                .contains("başarıyla"));
    }

    @Test
    void fotografGoruntulenebilmeli()
            throws Exception {

        login();

        byte[] bytes = {1, 2, 3};

        when(settingsService.getProfilePhoto(1L))
                .thenReturn(
                        new SettingsService.ProfilePhotoResponse(
                                bytes,
                                "image/png"
                        )
                );

        ServletOutputStream output =
                mock(ServletOutputStream.class);

        when(response.getOutputStream())
                .thenReturn(output);

        servlet.doGet(request, response);

        verify(response).setStatus(200);
        verify(response).setContentType("image/png");
        verify(response).setContentLength(3);

        verify(output).write(bytes);

        verify(response).setHeader(
                "Cache-Control", "private, no-store"
        );
    }

    @Test
    void fotografBulunamazsa404Donmeli()
            throws Exception {

        login();

        when(settingsService.getProfilePhoto(1L))
                .thenThrow(
                        new NoSuchFileException("profile.png")
                );

        servlet.doGet(request, response);

        verify(response).setStatus(404);
    }

    @Test
    void profilFotografiSilinebilmeli()
            throws Exception {

        login();

        servlet.doDelete(request, response);

        verify(settingsService)
                .deleteProfilePhoto(1L);

        verify(response).setStatus(200);
    }
}