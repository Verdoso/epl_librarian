package org.greeneyed.epl.librarian.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Configuració web de l'aplicació.
 */
@Configuration
public class WebConfiguration implements WebMvcConfigurer {

  /**
   * Registra la protecció contra peticions creuades per a tota l'API de
   * l'aplicació.
   *
   * @param registry registre d'interceptors de Spring MVC
   */
  /**
   * Registra el filtre de validació de la capçalera {@code Host} per a totes les
   * peticions, abans de qualsevol altre filtre.
   *
   * @param hostsPermesos hosts admesos, de la propietat
   *                      {@code librarian.hosts-permesos}
   * @return registre del filtre
   */
  @Bean
  public FilterRegistrationBean<ValidacioHostFilter> validacioHostFilter(
      @Value("${librarian.hosts-permesos:localhost,127.0.0.1,[::1]}") List<String> hostsPermesos) {
    FilterRegistrationBean<ValidacioHostFilter> registre = new FilterRegistrationBean<>(new ValidacioHostFilter(hostsPermesos));
    registre.addUrlPatterns("/*");
    registre.setOrder(Ordered.HIGHEST_PRECEDENCE);
    return registre;
  }

  @Override
  public void addInterceptors(@NonNull InterceptorRegistry registry) {
    registry.addInterceptor(new ProteccioCsrfInterceptor())
        .addPathPatterns("/librarian/**");
  }
}
