package ru.runa.wfe.redmine;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;

import com.taskadapter.redmineapi.RedmineManager;
import com.taskadapter.redmineapi.RedmineManagerFactory;

@Configuration
@PropertySource("classpath:redmine.properties")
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
}
