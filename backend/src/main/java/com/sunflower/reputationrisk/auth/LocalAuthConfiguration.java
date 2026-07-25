package com.sunflower.reputationrisk.auth;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;

@Configuration(proxyBeanMethods = false)
@Profile("local")
@EnableConfigurationProperties(LocalAuthProperties.class)
public class LocalAuthConfiguration {
    @Bean
    LocalAuthenticationProvider localAuthenticationProvider(LocalAuthRepository users) {
        return new LocalAuthenticationProvider(users);
    }

    @Bean
    AuthenticationManager localAuthenticationManager(LocalAuthenticationProvider provider) {
        return new ProviderManager(provider);
    }
}
