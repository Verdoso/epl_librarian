package org.greeneyed.epl.librarian.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Configuració web de l'aplicació.
 */
@Configuration
public class WebConfiguration implements WebMvcConfigurer {

  /**
   * Registra la protecció contra peticions creuades per a tota l'API de l'aplicació.
   *
   * @param registry registre d'interceptors de Spring MVC
   */
  @Override
  public void addInterceptors(@NonNull InterceptorRegistry registry) {
    registry.addInterceptor(new ProteccioCsrfInterceptor())
        .addPathPatterns("/librarian/**");
  }
}
