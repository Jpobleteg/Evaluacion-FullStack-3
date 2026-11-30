package cl.milsabores.api.config;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info=@Info(title="Pastelería Mil Sabores API",version="1.0",description="API REST para catálogo, usuarios, órdenes y contacto."),security=@SecurityRequirement(name="basicAuth"))
@SecurityScheme(name="basicAuth",type=SecuritySchemeType.HTTP,scheme="basic",description="Cuentas de demostración administradas por la aplicación.")
public class OpenApiConfig {}
