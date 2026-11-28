package com.dukaanvoice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.ByteArrayHttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

@Configuration
public class GeminiConfig {

    private final GeminiProperties geminiProperties;

    public GeminiConfig(GeminiProperties geminiProperties) {
        this.geminiProperties = geminiProperties;
    }

    @Bean
    public RestClient geminiRestClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) geminiProperties.getConnectTimeoutMs());
        factory.setReadTimeout((int) geminiProperties.getReadTimeoutMs());

        StringHttpMessageConverter stringConverter = new StringHttpMessageConverter(StandardCharsets.UTF_8);
        stringConverter.setSupportedMediaTypes(List.of(
                MediaType.APPLICATION_JSON,
                MediaType.TEXT_PLAIN,
                MediaType.APPLICATION_OCTET_STREAM,
                MediaType.ALL
        ));

        return RestClient.builder()
                .baseUrl(geminiProperties.getApiUrl())
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE, MediaType.ALL_VALUE)
                .requestFactory(factory)
                .messageConverters(converters -> {
                    converters.add(0, new ByteArrayHttpMessageConverter());
                    converters.add(1, stringConverter);
                })
                .build();
    }
}
