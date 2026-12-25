package com.socialnetwork.config;

import com.socialnetwork.common.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.ArrayList;
import java.util.List;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    /** Origin bổ sung khi deploy (VD domain Vercel), cách nhau dấu phẩy. Trống khi chạy local. */
    @Value("${app.cors.extra-origins:}")
    private List<String> extraCorsOrigins;

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http
    ) throws Exception {

        http
                // 1. KÍCH HOẠT CORS ĐỂ XỬ LÝ PREFLIGHT REQUEST
                .cors(Customizer.withDefaults())

                .csrf(AbstractHttpConfigurer::disable)

                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(
                                (request, response, authException) -> {
                                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                                }
                        )
                )

                .authorizeHttpRequests(auth -> auth
                        // Cho phép toàn bộ preflight request OPTIONS đi qua
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        .requestMatchers(HttpMethod.POST, "/api/auth/logout-all").authenticated()

                        // 1. PUBLIC ENDPOINTS
                        .requestMatchers(
                                "/api/health",
                                "/api/auth/**",
                                "/ws",                // handshake WebSocket; xác thực ở STOMP CONNECT
                                "/ws/**",
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs",
                                "/v3/api-docs/**"
                        ).permitAll()

                        // 2. PUBLIC API ĐĂNG KÝ USER
                        .requestMatchers(HttpMethod.POST, "/api/users").permitAll()

                        // POSTS: chưa đăng nhập chỉ xem được từng bài và trang bài của một người.
                        // Feed bắt buộc đăng nhập. PHẢI đặt TRƯỚC rule bên dưới vì "/api/posts/feed"
                        // cũng khớp mẫu "/api/posts/{id}".
                        .requestMatchers(HttpMethod.GET, "/api/posts/feed", "/api/posts/discover",
                                "/api/posts/search", "/api/posts/saved").authenticated()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/posts/{id}",
                                "/api/posts/user/{authorId}"
                        ).permitAll()

                        // 3. ADMIN APIS
                        .requestMatchers("/api/admin/**")
                        .hasRole("ADMIN")

                        // 4. MODERATOR APIS
                        .requestMatchers("/api/moderator/**")
                        .hasAnyRole("ADMIN", "MODERATOR")

                        // 5. CÁC API KHÁC THUỘC USER YÊU CẦU LOGIN
                        .requestMatchers("/api/users/**")
                        .hasAnyRole(
                                "USER",
                                "MODERATOR",
                                "ADMIN"
                        )

                        // /api/realtime/token, /api/files/** ... rơi vào đây → cần đăng nhập
                        .anyRequest()
                        .authenticated()
                )

                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        // Origin khi dev: Vite Web (5173), Expo Web (8081, 19006), Mobile local
        List<String> origins = new ArrayList<>(List.of(
                "http://localhost:5173",
                "http://127.0.0.1:5173",
                "http://localhost:8081",
                "http://127.0.0.1:8081",
                "http://localhost:19006",
                "http://127.0.0.1:19006",
                "http://localhost:3000",
                "http://10.0.2.2:*",       // Android Emulator
                "http://192.168.*:*"       // Thiết bị thật qua mạng LAN Wi-Fi
        ));

        // Origin khi deploy, lấy từ biến môi trường CORS_ORIGINS
        extraCorsOrigins.stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .forEach(origins::add);

        configuration.setAllowedOriginPatterns(origins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of("Set-Cookie", "Authorization"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}