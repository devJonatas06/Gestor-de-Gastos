package com.gastos.config;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpHeaders;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/** CORS e token como filtros. O CORS vem antes: a consulta prévia do navegador não leva o token. */
@Configuration
public class WebConfig {

    static final String APP_ORIGIN = "app://gastos";
    static final String DEV_ORIGIN = "http://127.0.0.1:5173";
    private static final String API = "/api/*";

    @Bean
    FilterRegistrationBean<CorsFilter> corsFilter(Environment environment) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(environment.acceptsProfiles(Profiles.of("dev"))
                ? List.of(APP_ORIGIN, DEV_ORIGIN) : List.of(APP_ORIGIN));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
        cors.setAllowedHeaders(List.of(SessionTokenFilter.HEADER, HttpHeaders.CONTENT_TYPE));
        cors.setExposedHeaders(List.of(HttpHeaders.CONTENT_DISPOSITION));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);

        FilterRegistrationBean<CorsFilter> registration = new FilterRegistrationBean<>(new CorsFilter(source));
        registration.addUrlPatterns(API);
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    @Bean
    FilterRegistrationBean<SessionTokenFilter> sessionTokenFilter(@Value("${GASTOS_SESSION_TOKEN:}") String token) {
        FilterRegistrationBean<SessionTokenFilter> registration =
                new FilterRegistrationBean<>(new SessionTokenFilter(token));
        registration.addUrlPatterns(API);
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
        return registration;
    }
}
