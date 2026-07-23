package com.sunflower.reputationrisk.infrastructure.configuration;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile({"local", "mock-local"})
@MapperScan(basePackages = {
        "com.sunflower.reputationrisk.infrastructure.persistence.mapper",
        "com.sunflower.reputationrisk.opinion.query",
        "com.sunflower.reputationrisk.event.query"
})
public class MyBatisConfiguration {
}
