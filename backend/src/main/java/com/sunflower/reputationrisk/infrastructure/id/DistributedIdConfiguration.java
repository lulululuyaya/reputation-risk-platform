package com.sunflower.reputationrisk.infrastructure.id;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Production deployments must set ID_WORKER_ID to a distinct value on every node. */
@Configuration
public class DistributedIdConfiguration {
    @Bean
    DistributedIdGenerator distributedIdGenerator(@Value("${ID_WORKER_ID:${id.worker-id:0}}") int workerId) {
        return new DistributedIdGenerator(workerId);
    }
}
