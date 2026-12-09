package mx.unam.aragon.tsp.medisync.config;

import java.io.IOException;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Sirve la página de React (compilada en classpath:/static) desde el mismo servidor.
 *
 * Si se pide una ruta de React como /pacientes o /agenda, que no es un archivo,
 * se devuelve index.html para que React Router muestre la pantalla correcta.
 * Las rutas /api/... nunca se redirigen a la página.
 */
@Configuration
public class SpaWebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String resourcePath, Resource location) throws IOException {
                        if (!resourcePath.isEmpty()) {
                            Resource solicitado = location.createRelative(resourcePath);
                            if (solicitado.exists() && solicitado.isReadable()) {
                                return solicitado;
                            }
                        }

                        // Las rutas de la API y los archivos que no existen responden 404
                        if (resourcePath.startsWith("api/") || resourcePath.contains(".")) {
                            return null;
                        }

                        Resource index = location.createRelative("index.html");
                        return index.exists() && index.isReadable() ? index : null;
                    }
                });
    }
}
