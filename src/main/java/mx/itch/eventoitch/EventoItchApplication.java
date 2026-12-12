package mx.itch.eventoitch;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class EventoItchApplication {

    public static void main(String[] args) {
        // Todas las validaciones de "fecha actual o posterior" usan la hora de México
        TimeZone.setDefault(TimeZone.getTimeZone("America/Mexico_City"));
        SpringApplication.run(EventoItchApplication.class, args);
    }
}
