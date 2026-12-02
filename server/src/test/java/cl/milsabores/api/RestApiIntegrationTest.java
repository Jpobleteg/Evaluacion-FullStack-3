package cl.milsabores.api;

import cl.milsabores.api.dto.ApiDtos.AuthResponse;
import cl.milsabores.api.dto.ApiDtos.LoginRequest;
import jakarta.servlet.http.Cookie;
import cl.milsabores.api.repository.RefreshTokenRepository;
import cl.milsabores.api.repository.UserRepository;
import cl.milsabores.api.service.JwtTokenService;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RestApiIntegrationTest {
    private static final String TEST_JWT_SECRET = generateTestJwtSecret();

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired JwtDecoder jwtDecoder;
    @Autowired UserRepository users;
    @Autowired RefreshTokenRepository refreshTokens;

    @DynamicPropertySource
    @SuppressWarnings("unused") // Invocado por Spring Test al preparar el contexto.
    static void jwtProperties(DynamicPropertyRegistry registry) {
        registry.add("app.security.jwt.secret-base64", () -> TEST_JWT_SECRET);
    }

    private static String generateTestJwtSecret() {
        byte[] secret = new byte[48];
        new SecureRandom().nextBytes(secret);
        return Base64.getEncoder().encodeToString(secret);
    }

    @Test
    void healthChecksDatabaseConnection() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk())
            .andExpect(jsonPath("$.ok").value(true)).andExpect(jsonPath("$.database").value("connected"));
    }

    @Test
    void reportsReadAggregatesFromDatabase() throws Exception {
        mvc.perform(get("/api/reports/summary")).andExpect(status().isUnauthorized());
        var admin=bearer(login("admin@duoc.cl","admin123").auth().accessToken());
        mvc.perform(get("/api/reports/summary").with(admin)).andExpect(status().isOk())
            .andExpect(jsonPath("$.ventasTotales").isNumber())
            .andExpect(jsonPath("$.ordenesTotales").isNumber())
            .andExpect(jsonPath("$.productosCriticos").isNumber());
    }

    @Test
    void swaggerPublishesCrudRoutes() throws Exception {
        mvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/api/products'].get").exists())
            .andExpect(jsonPath("$.paths['/api/products'].post").exists())
            .andExpect(jsonPath("$.paths['/api/products/{code}'].put").exists())
            .andExpect(jsonPath("$.paths['/api/products/{code}'].delete").exists())
            .andExpect(jsonPath("$.paths['/api/categories'].post").exists())
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"));
    }

    @Test
    void loginRejectsInvalidCredentialsAndEnforcesJwtRoles() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@duoc.cl\",\"password\":\"incorrecta\"}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized());

        String customerToken = login("rosa@gmail.com", "rosa1234").auth().accessToken();
        mvc.perform(get("/api/users").with(bearer(customerToken))).andExpect(status().isForbidden());

        String adminToken = login("admin@duoc.cl", "admin123").auth().accessToken();
        mvc.perform(get("/api/users").with(bearer(adminToken))).andExpect(status().isOk());
    }

    @Test
    void registrationAlwaysCreatesAClientAndStartsAnHttpOnlyRefreshSession() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"run":"123456785","firstName":"Juan","lastName":"Perez","email":"juan@example.com",
                     "password":"clave123","birthDate":"1995-04-12","region":"Metropolitana",
                     "commune":"Santiago","address":"Calle 1","promoCode":""}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.role").value("CLIENTE"))
            .andExpect(jsonPath("$.refreshToken").doesNotExist())
            .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
            .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.allOf(
                org.hamcrest.Matchers.containsString("HttpOnly"),
                org.hamcrest.Matchers.containsString("SameSite=Strict"),
                org.hamcrest.Matchers.containsString("Path=/api/auth")
            )));
    }

    @Test
    void registrationAllowsAnOptionalBirthDate() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"run":"123456786","firstName":"Ana","lastName":"Prueba","email":"ana@example.com",
                     "password":"clave123","region":"Metropolitana","commune":"Santiago",
                     "address":"Calle 2","promoCode":""}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.birthDate").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void rejectsTamperedJwt() throws Exception {
        String token = login("admin@duoc.cl", "admin123").auth().accessToken();
        String tamperedToken = token.substring(0, token.lastIndexOf('.') + 1) + "invalid-signature";
        mvc.perform(get("/api/users").with(bearer(tamperedToken))).andExpect(status().isUnauthorized());
    }

    @Test
    void jwtValidationRejectsExpiredTokensAndUnexpectedAudiences() {
        var admin = users.findByEmailIgnoreCase("admin@duoc.cl").orElseThrow();
        JwtTokenService expiredTokenService = new JwtTokenService(
            jwtEncoder,
            Clock.offset(Clock.systemUTC(), Duration.ofHours(-1)),
            "mil-sabores-api",
            "mil-sabores-api",
            Duration.ofMinutes(15)
        );
        JwtTokenService wrongAudienceTokenService = new JwtTokenService(
            jwtEncoder,
            Clock.systemUTC(),
            "mil-sabores-api",
            "unexpected-audience",
            Duration.ofMinutes(15)
        );

        JwtValidationException expiredException = assertThrows(JwtValidationException.class,
            () -> jwtDecoder.decode(expiredTokenService.issue(admin).value()));
        JwtValidationException audienceException = assertThrows(JwtValidationException.class,
            () -> jwtDecoder.decode(wrongAudienceTokenService.issue(admin).value()));
        assertNotNull(expiredException);
        assertNotNull(audienceException);
    }

    @Test
    void rotatesRefreshTokensAndRevokesReusedTokenFamily() throws Exception {
        TestSession initial = login("admin@duoc.cl", "admin123");
        TestSession rotated = refresh(initial.refreshToken());

        assertNotEquals(initial.refreshToken(), rotated.refreshToken());
        mvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", initial.refreshToken())))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users").with(bearer(rotated.auth().accessToken())))
            .andExpect(status().isOk());

        mvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", rotated.refreshToken())))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesRefreshToken() throws Exception {
        TestSession session = login("admin@duoc.cl", "admin123");
        String refreshTokenHash = HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(session.refreshToken().getBytes(StandardCharsets.UTF_8))
        );
        assertTrue(refreshTokens.findById(refreshTokenHash).isPresent());
        assertFalse(refreshTokens.findById(session.refreshToken()).isPresent());

        mvc.perform(post("/api/auth/logout").cookie(new Cookie("refresh_token", session.refreshToken())))
            .andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", session.refreshToken())))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void categoriesCanBeCreatedReadUpdatedAndDeleted() throws Exception {
        var admin=bearer(login("admin@duoc.cl","admin123").auth().accessToken());
        mvc.perform(post("/api/categories").with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Categoría de prueba\",\"description\":\"Creada en integración\"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value("categoria-de-prueba"));
        mvc.perform(get("/api/categories/categoria-de-prueba")).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Categoría de prueba"));
        mvc.perform(put("/api/categories/categoria-de-prueba").with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Categoría actualizada\",\"description\":\"Actualizada\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Categoría actualizada"));
        mvc.perform(delete("/api/categories/categoria-de-prueba").with(admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/categories/categoria-de-prueba")).andExpect(status().isNotFound());
    }

    @Test
    void productsCanBeCreatedReadUpdatedAndDeleted() throws Exception {
        var admin=bearer(login("admin@duoc.cl","admin123").auth().accessToken());
        String initial="{\"code\":\"QA900\",\"categoryId\":\"tortas-cuadradas\",\"name\":\"Producto de prueba\",\"description\":\"Inicial\",\"price\":12000,\"offerPrice\":null,\"stock\":5,\"criticalStock\":1,\"customizable\":false,\"image\":\"\"}";
        mvc.perform(post("/api/products").with(admin).contentType(MediaType.APPLICATION_JSON).content(initial))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.code").value("QA900"));
        mvc.perform(get("/api/products/QA900")).andExpect(status().isOk()).andExpect(jsonPath("$.price").value(12000));
        mvc.perform(put("/api/products/QA900").with(admin).contentType(MediaType.APPLICATION_JSON)
                .content(initial.replace("Producto de prueba","Producto actualizado").replace("12000","15000")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.price").value(15000));
        mvc.perform(delete("/api/products/QA900").with(admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/products/QA900")).andExpect(status().isNotFound());
    }

    @Test
    void usersCanBeCreatedReadUpdatedAndDeletedWithoutReturningPassword() throws Exception {
        var admin=bearer(login("admin@duoc.cl","admin123").auth().accessToken());
        String initial="{\"run\":\"88000001\",\"firstName\":\"Test\",\"lastName\":\"User\",\"email\":\"test.user@example.com\",\"password\":\"clave123\",\"birthDate\":\"1995-04-12\",\"role\":\"CLIENTE\",\"region\":\"Metropolitana\",\"commune\":\"Santiago\",\"address\":\"Calle 1\",\"promoCode\":\"\"}";
        mvc.perform(post("/api/users").with(admin).contentType(MediaType.APPLICATION_JSON).content(initial))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.run").value("88000001")).andExpect(jsonPath("$.passwordHash").doesNotExist());
        mvc.perform(get("/api/users/88000001").with(admin)).andExpect(status().isOk()).andExpect(jsonPath("$.email").value("test.user@example.com"));
        mvc.perform(put("/api/users/88000001").with(admin).contentType(MediaType.APPLICATION_JSON)
                .content(initial.replace("Test","Actualizado").replace(",\"password\":\"clave123\"","")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.firstName").value("Actualizado"));
        mvc.perform(delete("/api/users/88000001").with(admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/users/88000001").with(admin)).andExpect(status().isNotFound());
    }

    @Test
    void userCanUpdateOwnProfileWithoutChangingRole() throws Exception {
        String token=login("rosa@gmail.com","rosa1234").auth().accessToken();
        mvc.perform(put("/api/users/me").with(bearer(token)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"Rosa Actualizada\",\"lastName\":\"Pérez Rojas\",\"birthDate\":\"1965-03-21\",\"region\":\"Región del Biobío\",\"commune\":\"Concepción\",\"address\":\"Calle Nueva 10\",\"promoCode\":\"FELICES50\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.firstName").value("Rosa Actualizada"))
            .andExpect(jsonPath("$.role").value("CLIENTE"));
        assertEquals("Calle Nueva 10",users.findByEmailIgnoreCase("rosa@gmail.com").orElseThrow().getAddress());
    }

    @Test
    void contactMessagesPersistInDatabaseAndRequireAdminToList() throws Exception {
        mvc.perform(get("/api/messages")).andExpect(status().isUnauthorized());
        String customerToken=login("rosa@gmail.com","rosa1234").auth().accessToken();
        mvc.perform(get("/api/messages").with(bearer(customerToken))).andExpect(status().isForbidden());
        var admin=bearer(login("admin@duoc.cl","admin123").auth().accessToken());
        String created=mvc.perform(post("/api/messages").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Contacto Web\",\"email\":\"\",\"subject\":\"Consulta\",\"message\":\"Mensaje guardado en PostgreSQL\"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNumber())
            .andReturn().getResponse().getContentAsString();
        long id=objectMapper.readTree(created).get("id").longValue();
        String listing=mvc.perform(get("/api/messages").with(admin)).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        boolean listed=false;
        for(var message:objectMapper.readTree(listing))if(message.get("id").longValue()==id&&"Mensaje guardado en PostgreSQL".equals(message.get("message").asString()))listed=true;
        assertTrue(listed);
        mvc.perform(put("/api/messages/"+id).with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Contacto Editado\",\"email\":\"\",\"subject\":\"Seguimiento\",\"message\":\"Mensaje actualizado\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Contacto Editado"));
        mvc.perform(delete("/api/messages/"+id).with(admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/messages/"+id).with(admin)).andExpect(status().isNotFound());
    }

    @Test
    void orderCrudKeepsStockConsistent() throws Exception {
        var admin=bearer(login("admin@duoc.cl","admin123").auth().accessToken());
        mvc.perform(get("/api/products/TC001")).andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(10));
        LocalDate delivery=LocalDate.now().plusDays(2);
        while(delivery.getDayOfWeek().getValue()==7)delivery=delivery.plusDays(1);
        String body="{\"items\":[{\"code\":\"TC001\",\"quantity\":1,\"size\":\"S\",\"message\":\"\"}],\"customer\":{\"name\":\"Invitada\",\"surname\":\"Prueba\",\"email\":\"guest@example.com\"},\"delivery\":{\"date\":\""+delivery+"\",\"address\":\"Calle 2\",\"region\":\"Metropolitana\",\"commune\":\"Santiago\",\"instructions\":\"\"},\"cardNumber\":\"4111 1111 1111 1111\"}";
        String orderJson=mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.subtotal").value(45000)).andExpect(jsonPath("$.total").value(45000))
            .andReturn().getResponse().getContentAsString();
        String number=orderJson.split("\\\"number\\\":\\\"")[1].split("\\\"")[0];
        mvc.perform(get("/api/orders/"+number).with(admin)).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].code").value("TC001"));
        mvc.perform(get("/api/products/TC001")).andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(9));
        mvc.perform(put("/api/orders/"+number).with(admin).contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"LISTO\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("LISTO"));
        mvc.perform(delete("/api/orders/"+number).with(admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/products/TC001")).andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(10));
    }

    private TestSession login(String email, String password) throws Exception {
        var result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.refreshToken").doesNotExist())
            .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.allOf(
                org.hamcrest.Matchers.containsString("HttpOnly"),
                org.hamcrest.Matchers.containsString("SameSite=Strict"),
                org.hamcrest.Matchers.containsString("Path=/api/auth")
            )))
            .andReturn()
            .getResponse();
        return new TestSession(
            objectMapper.readValue(result.getContentAsString(), AuthResponse.class),
            result.getCookie("refresh_token").getValue()
        );
    }

    private TestSession refresh(String refreshToken) throws Exception {
        var result = mvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", refreshToken)))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andReturn()
            .getResponse();
        return new TestSession(
            objectMapper.readValue(result.getContentAsString(), AuthResponse.class),
            result.getCookie("refresh_token").getValue()
        );
    }

    private RequestPostProcessor bearer(String token) {
        return request -> {
            request.addHeader("Authorization", "Bearer " + token);
            return request;
        };
    }

    private record TestSession(AuthResponse auth, String refreshToken) {}
}
