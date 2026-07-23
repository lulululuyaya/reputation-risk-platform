package com.sunflower.reputationrisk.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration(proxyBeanMethods = false)
@Profile("local")
@EnableConfigurationProperties(LocalAuthProperties.class)
public class LocalAuthConfiguration {
    @Bean
    FilterRegistrationBean<LocalJwtAuthenticationFilter> localJwtAuthenticationFilter(LocalAuthService auth, LocalAuthorizationPolicy access, ObjectMapper json) {
        FilterRegistrationBean<LocalJwtAuthenticationFilter> registration = new FilterRegistrationBean<>(new LocalJwtAuthenticationFilter(auth, access, json));
        registration.addUrlPatterns("/api/v1/*");
        registration.setOrder(-100);
        return registration;
    }
}
