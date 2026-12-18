package cl.duoc.bff.config;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collection;
import java.util.List;

/**
 * Toda peticion debe traer un JWT valido de Azure (firma, expiracion, issuer y audiencia).
 * Sin token: 401. Con token pero sin el rol necesario: 403.
 * Los roles vienen en el claim "roles" (App roles de Entra ID).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    public static final String ROL_ADMIN = "Ventas.Admin";
    public static final String ROL_CLIENTE = "Ventas.Cliente";

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                    .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/eventos").hasAnyRole(ROL_ADMIN, ROL_CLIENTE)
                    .requestMatchers(HttpMethod.POST, "/api/compras").hasAnyRole(ROL_ADMIN, ROL_CLIENTE)
                    .requestMatchers(HttpMethod.GET, "/api/compras/*/comprobante").hasAnyRole(ROL_ADMIN, ROL_CLIENTE)
                    .anyRequest().hasRole(ROL_ADMIN))
            .oauth2ResourceServer(oauth2 -> oauth2
                    .jwt(jwt -> jwt.jwtAuthenticationConverter(rolesDeAzure())));
        return http.build();
    }

    private JwtAuthenticationConverter rolesDeAzure() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            List<String> roles = jwt.getClaimAsStringList("roles");
            if (roles == null) {
                return List.of();
            }
            Collection<GrantedAuthority> permisos = new java.util.ArrayList<>();
            roles.forEach(r -> permisos.add(new SimpleGrantedAuthority("ROLE_" + r)));
            return permisos;
        });
        return converter;
    }
}
