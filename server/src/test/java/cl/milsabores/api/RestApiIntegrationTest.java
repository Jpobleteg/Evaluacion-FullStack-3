package cl.milsabores.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import java.time.LocalDate;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RestApiIntegrationTest {
    @Autowired MockMvc mvc;

    @Test
    void healthChecksDatabaseConnection() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk())
            .andExpect(jsonPath("$.ok").value(true)).andExpect(jsonPath("$.database").value("connected"));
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
            .andExpect(jsonPath("$.components.securitySchemes.basicAuth").exists());
    }

    @Test
    void categoriesCanBeCreatedReadUpdatedAndDeleted() throws Exception {
        var admin=httpBasic("admin@duoc.cl","admin123");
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
        var admin=httpBasic("admin@duoc.cl","admin123");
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
        var admin=httpBasic("admin@duoc.cl","admin123");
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
    void orderCrudKeepsStockConsistent() throws Exception {
        var admin=httpBasic("admin@duoc.cl","admin123");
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
}
