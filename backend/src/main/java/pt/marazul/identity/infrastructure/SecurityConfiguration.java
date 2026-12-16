package pt.marazul.identity.infrastructure;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.session.NullAuthenticatedSessionStrategy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountService;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfiguration {
    static final String[] PUBLIC_ENDPOINTS = {
            "/api/auth/login", "/api/auth/logout", "/api/auth/csrf", "/error",
            "/actuator/health", "/actuator/health/**", "/actuator/prometheus",
            "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**",
            "/gbfs/**"
    };

    static final String[] GUEST_LOGIN_ENDPOINTS = {"/api/auth/guest", "/api/auth/guest/session"};

    static final String[] GUEST_BEARER_ENDPOINTS = {"/api/guests/**"};

    static final String[] GUEST_SEARCH_ENDPOINTS = {"/api/hubs/*/vehicles", "/api/hubs/*/percurso"};

    static final String GUEST_NETWORK_ENDPOINT = "/api/locations";

    static final String[] GUEST_BOOKING_ENDPOINTS = {"/api/bookings", "/api/bookings/**"};

    static final String[] COORDINATOR_TRIP_ENDPOINTS = {"/api/trips/in-progress", "/api/trips/*/forced-close"};

    static final String[] GUEST_TRIP_ENDPOINTS = {"/api/trips", "/api/trips/**"};

    static final String[] GUEST_CHARGES_ENDPOINTS = {"/api/charges", "/api/charges/**"};

    static final String[] GUEST_ENDPOINTS_UNTIL_GUEST_LOGIN = {"/api/telemetry/**"};

    @Bean
    PasswordEncoder passwordEncoder() {
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    @Bean
    UserDetailsService emptyDefaultUserDetailsService() {
        return new InMemoryUserDetailsManager();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwt, StaffAccountService accounts,
                                            GuestLoginService guestLogin,
                                            ObjectProvider<ActiveUsersTracker> activeUsers,
                                            ObjectMapper objectMapper) throws Exception {
        http
                .csrf(csrf -> csrf
                        .csrfTokenRepository(new CookieCsrfTokenRepository())
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                        .sessionAuthenticationStrategy(new NullAuthenticatedSessionStrategy()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                        .requestMatchers(GUEST_LOGIN_ENDPOINTS).permitAll()
                        .requestMatchers(GUEST_BEARER_ENDPOINTS).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/stays").hasRole("ADMINISTRATOR")
                        .requestMatchers(GUEST_BOOKING_ENDPOINTS).hasRole("GUEST")
                        .requestMatchers(COORDINATOR_TRIP_ENDPOINTS).hasRole("COORDINATOR")
                        .requestMatchers(GUEST_TRIP_ENDPOINTS).hasRole("GUEST")
                        .requestMatchers(GUEST_CHARGES_ENDPOINTS).hasRole("GUEST")
                        .requestMatchers(GUEST_ENDPOINTS_UNTIL_GUEST_LOGIN).permitAll()
                        .requestMatchers(HttpMethod.GET, GUEST_SEARCH_ENDPOINTS).authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/contract").hasRole("ADMINISTRATOR")
                        .anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, exception) -> writeProblem(
                                objectMapper, response, HttpStatus.UNAUTHORIZED, "Não autenticado",
                                "É necessário autenticar-se para aceder a este recurso.",
                                "urn:marazul:erro:nao-autenticado", request.getRequestURI()))
                        .accessDeniedHandler((request, response, exception) -> writeProblem(
                                objectMapper, response, HttpStatus.FORBIDDEN, "Acesso negado",
                                "O utilizador autenticado não tem permissão para aceder a este recurso.",
                                "urn:marazul:erro:acesso-negado", request.getRequestURI())))
                .addFilterBefore(new JwtAuthenticationFilter(jwt, accounts), UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(new GuestBearerAuthenticationFilter(guestLogin, guestBearerRequests(),
                        guestOnlyRequests()), JwtAuthenticationFilter.class);
        activeUsers.ifAvailable(tracker ->
                http.addFilterAfter(new ActiveUsersFilter(tracker), GuestBearerAuthenticationFilter.class));
        return http.build();
    }

    private static RequestMatcher guestBearerRequests() {
        PathPatternRequestMatcher.Builder paths = PathPatternRequestMatcher.withDefaults();
        List<RequestMatcher> matchers = new ArrayList<>();
        for (String pattern : GUEST_SEARCH_ENDPOINTS) {
            matchers.add(paths.matcher(HttpMethod.GET, pattern));
        }
        matchers.add(paths.matcher(HttpMethod.GET, GUEST_NETWORK_ENDPOINT));
        addGuestOnlyMatchers(paths, matchers);
        return new OrRequestMatcher(matchers);
    }

    private static RequestMatcher guestOnlyRequests() {
        PathPatternRequestMatcher.Builder paths = PathPatternRequestMatcher.withDefaults();
        List<RequestMatcher> matchers = new ArrayList<>();
        addGuestOnlyMatchers(paths, matchers);
        return new OrRequestMatcher(matchers);
    }

    private static void addGuestOnlyMatchers(PathPatternRequestMatcher.Builder paths, List<RequestMatcher> matchers) {
        for (String pattern : GUEST_BOOKING_ENDPOINTS) {
            matchers.add(paths.matcher(pattern));
        }
        for (String pattern : GUEST_TRIP_ENDPOINTS) {
            matchers.add(paths.matcher(pattern));
        }
        for (String pattern : GUEST_CHARGES_ENDPOINTS) {
            matchers.add(paths.matcher(HttpMethod.GET, pattern));
        }
    }

    private static void writeProblem(ObjectMapper objectMapper, jakarta.servlet.http.HttpServletResponse response,
                                     HttpStatus status, String title, String detail, String type, String instance)
            throws java.io.IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(type));
        problem.setTitle(title);
        problem.setInstance(URI.create(instance));
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
