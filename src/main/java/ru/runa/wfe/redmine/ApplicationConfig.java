package ru.runa.wfe.redmine;

import com.taskadapter.redmineapi.RedmineManager;
import com.taskadapter.redmineapi.RedmineManagerFactory;
import java.util.concurrent.Executor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@PropertySource("classpath:redmine.properties")
@EnableAsync
public class ApplicationConfig {

    @Bean
    static PropertySourcesPlaceholderConfigurer propertySourcesPlaceholderConfigurer() {
        return new PropertySourcesPlaceholderConfigurer();
    }

    @Bean
    RedmineManager redmineManager(@Value("${redmine.url}") String redmineUrl,
                                  @Value("${redmine.apiKey}") String apiKey) {
        return RedmineManagerFactory.createWithApiKey(redmineUrl, apiKey);
    }

    @Bean
    Executor taskExecutor() {
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setCorePoolSize(3);
        ex.setMaxPoolSize(3);
        ex.setThreadNamePrefix("redmine-chat-listener-");
        ex.setAwaitTerminationSeconds(60);
        ex.initialize();

        return ex;
    }
}
