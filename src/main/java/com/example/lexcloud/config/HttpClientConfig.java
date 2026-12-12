package com.example.lexcloud.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.time.Duration;

/**
 * Cliente HTTP compartido (A13).
 *
 * <p>Un único {@link RestTemplate} para toda la aplicación, con timeouts
 * explícitos: sin ellos, una llamada a un servicio externo colgado deja el
 * hilo del request esperando indefinidamente. Los servicios deben inyectar
 * este bean y nunca instanciar uno nuevo por llamada.</p>
 *
 * <p>Spring Boot 4 eliminó {@code RestTemplateBuilder}; el equivalente es
 * construir la factoría directamente y pasarla al constructor.</p>
 */
@Configuration
public class HttpClientConfig {

    /** Tiempo máximo para establecer la conexión. */
    public static final Duration CONNECT_TIMEOUT = Duration.ofMillis(5000);

    /** Tiempo máximo esperando la respuesta una vez conectado. */
    public static final Duration READ_TIMEOUT = Duration.ofMillis(30000);

    @Bean
    public RestTemplate restTemplate() {
        // OWASP: sin seguir redirecciones. Este cliente lleva la key de
        // servicio del storage en el header Authorization: un 3xx del
        // destino (o de un intermediario) no debe reenviar esa petición
        // —con sus headers— a otra URL. Un redirect del storage es un
        // error de configuración y debe verse como respuesta 3xx, no
        // seguirse en silencio. HttpURLConnection sigue redirects por
        // defecto en GET/HEAD; se apaga por conexión (no el estático
        // global, que afectaría a todo el proceso).
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory() {
            @Override
            protected void prepareConnection(HttpURLConnection connection, String httpMethod)
                    throws IOException {
                super.prepareConnection(connection, httpMethod);
                connection.setInstanceFollowRedirects(false);
            }
        };
        factory.setConnectTimeout(CONNECT_TIMEOUT);
        factory.setReadTimeout(READ_TIMEOUT);
        return new RestTemplate(factory);
    }
}
