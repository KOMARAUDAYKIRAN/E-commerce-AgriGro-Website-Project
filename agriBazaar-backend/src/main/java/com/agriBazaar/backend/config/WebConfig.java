package com.agriBazaar.backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import java.nio.file.Path;
import java.io.IOException;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.resource.PathResourceResolver;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final String location;
    public WebConfig(@Value("${app.upload-dir}") String directory) {
        String uri = Path.of(directory).toAbsolutePath().normalize().toUri().toString();
        location = uri.endsWith("/") ? uri : uri+"/";
    }
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/**").addResourceLocations(location)
                .resourceChain(false).addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String resourcePath, Resource directory) throws IOException {
                        if (!resourcePath.matches("(?i)[a-z0-9_.-]+\\.(png|jpe?g)")) return null;
                        return super.getResource(resourcePath, directory);
                    }
                });
    }
}
