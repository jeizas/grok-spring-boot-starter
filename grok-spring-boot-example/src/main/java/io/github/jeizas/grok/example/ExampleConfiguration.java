package io.github.jeizas.grok.example;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ExampleConfiguration {

    @Bean(name = "grokStreamExecutor", destroyMethod = "shutdown")
    public ExecutorService grokStreamExecutor() {
        return Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "grok-sse");
            thread.setDaemon(true);
            return thread;
        });
    }
}
