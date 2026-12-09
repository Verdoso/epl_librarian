package org.greeneyed.epl.librarian.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.jspecify.annotations.NonNull;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Configuración web de la aplicación.
 */
@Configuration
public class WebConfiguration implements WebMvcConfigurer {

  /**
   * Registra el filtro de validación de la cabecera {@code Host} para todas las
   * peticiones, antes de cualquier otro filtro.
   *
   * @param hostsPermitidos hosts admitidos, de la propiedad
   *                        {@code librarian.hosts-permitidos}
   * @return registro del filtro
   */
  @Bean
  public FilterRegistrationBean<ValidacionHostFilter> validacionHostFilter(
      @Value("${librarian.hosts-permitidos:localhost,127.0.0.1,[::1]}") List<String> hostsPermitidos) {
    FilterRegistrationBean<ValidacionHostFilter> registro = new FilterRegistrationBean<>(new ValidacionHostFilter(hostsPermitidos));
    registro.addUrlPatterns("/*");
    registro.setOrder(Ordered.HIGHEST_PRECEDENCE);
    return registro;
  }

  /**
   * Registra la protección contra peticiones cruzadas para toda la API de la
   * aplicación.
   *
   * @param registry registro de interceptores de Spring MVC
   */
  @Override
  public void addInterceptors(@NonNull InterceptorRegistry registry) {
    registry.addInterceptor(new ProteccionCsrfInterceptor())
        .addPathPatterns("/librarian/**");
  }
}
