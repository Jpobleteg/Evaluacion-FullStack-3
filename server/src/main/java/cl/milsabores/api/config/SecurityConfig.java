package cl.milsabores.api.config;
import cl.milsabores.api.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.Arrays;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @SuppressWarnings("unused") // Spring consume este bean por inyección.
    @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
    @SuppressWarnings("unused") // Bean solicitado por AuthService.
    @Bean AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }
    @SuppressWarnings("unused") // Inyectado en el filtro JWT.
    @Bean JwtAuthenticationConverter jwtAuthenticationConverter(){
        JwtGrantedAuthoritiesConverter authorities=new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter=new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }
    @SuppressWarnings("unused") // Spring lo conecta con el proveedor de autenticación.
    @Bean UserDetailsService userDetailsService(UserRepository users){
        return email->users.findByEmailIgnoreCase(email).map(account->User.withUsername(account.getEmail())
            .password(account.getPasswordHash()).roles(account.getRole().name()).build())
            .orElseThrow(()->new UsernameNotFoundException("Usuario no encontrado"));
    }
    @SuppressWarnings("unused") // Filtro de seguridad principal administrado por Spring.
    @Bean SecurityFilterChain securityFilterChain(HttpSecurity http,JwtAuthenticationConverter jwtAuthenticationConverter) throws Exception {
        return http.csrf(csrf->csrf.disable()).cors(cors->{})
            .sessionManagement(session->session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth->auth
                .requestMatchers("/swagger-ui.html","/swagger-ui/**","/v3/api-docs/**","/api/health").permitAll()
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers(HttpMethod.GET,"/api/products/**","/api/categories/**").permitAll()
                .requestMatchers(HttpMethod.POST,"/api/orders","/api/messages").permitAll()
                .requestMatchers(HttpMethod.GET,"/api/orders/**").hasAnyRole("ADMINISTRADOR","VENDEDOR","CLIENTE")
                .requestMatchers(HttpMethod.PUT,"/api/orders/**").hasAnyRole("ADMINISTRADOR","VENDEDOR")
                .requestMatchers(HttpMethod.DELETE,"/api/orders/**").hasRole("ADMINISTRADOR")
                .requestMatchers(HttpMethod.PUT,"/api/users/me").authenticated()
                .requestMatchers("/api/products/**","/api/categories/**","/api/users/**","/api/reports/**","/api/messages/**").hasRole("ADMINISTRADOR")
                .anyRequest().authenticated())
            .oauth2ResourceServer(resource->resource.jwt(jwt->jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
            .build();
    }
    @SuppressWarnings("unused") // Spring lo conecta automáticamente con CORS.
    @Bean CorsConfigurationSource corsConfigurationSource(@Value("${app.cors-origins}") String origins){
        CorsConfiguration configuration=new CorsConfiguration();
        configuration.setAllowedOrigins(Arrays.stream(origins.split(",")).map(origin->origin.trim()).toList());
        configuration.setAllowCredentials(true);
        configuration.setAllowedMethods(Arrays.asList("GET","POST","PUT","PATCH","DELETE","OPTIONS"));
        configuration.setAllowedHeaders(Arrays.asList("Authorization","Content-Type"));
        UrlBasedCorsConfigurationSource source=new UrlBasedCorsConfigurationSource();source.registerCorsConfiguration("/**",configuration);return source;
    }
}
