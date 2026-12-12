package mx.itch.eventoitch.config;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class AppConfig implements WebMvcConfigurer {

    @Value("${eventoitch.zona-horaria:America/Mexico_City}")
    private String zona;

    @Value("${eventoitch.upload-dir:uploads}")
    private String uploadDir;

    /** Reloj único de la aplicación (facilita las validaciones de fecha). */
    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of(zona));
    }

    /** Cliente HTTP para consumir la API del clima. */
    @Bean
    public RestClient restClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(8000);
        return RestClient.builder().requestFactory(factory).build();
    }

    /** Sirve las fotografías subidas (/uploads/**) desde la carpeta configurada. */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path ruta = Paths.get(uploadDir).toAbsolutePath().normalize();
        registry.addResourceHandler("/uploads/**").addResourceLocations("file:" + ruta + "/");
    }
}
