package com.artvault.artvaultbackend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {

        registry.addMapping("/api/**")
                .allowedOriginPatterns(
                        "http://localhost:5500",
                        "http://127.0.0.1:5500",

                        // Cloudflare
                        "https://artvault.sripathiasish.workers.dev",

                        // Old Netlify address (kept for reference)
                        "https://artvault-gallery.netlify.app",
                        "https://*.artvault-gallery.netlify.app"
                )
                .allowedMethods(
                        "GET",
                        "POST",
                        "PUT",
                        "DELETE",
                        "OPTIONS"
                )
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }
}