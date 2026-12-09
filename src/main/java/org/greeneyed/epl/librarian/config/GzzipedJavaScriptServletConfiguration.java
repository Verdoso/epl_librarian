package org.greeneyed.epl.librarian.config;

import java.io.IOException;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;

/**
 * Sirve el JavaScript precomprimido ({@code *.js.gz}) como JavaScript
 * codificado en gzip, para que el navegador lo descomprima y lo ejecute.
 */
@Configuration
public class GzzipedJavaScriptServletConfiguration {

  static final String TIPO_JAVASCRIPT = "text/javascript";

  @Bean
  FilterRegistrationBean<ContentEncodingGzipFilter> contentEncodingGzipFilterFilterRegistration() {
    FilterRegistrationBean<ContentEncodingGzipFilter> registration = new FilterRegistrationBean<>();
    registration.setFilter(new ContentEncodingGzipFilter());
    registration.addUrlPatterns("*.js.gz");
    registration.setName("ContentEncodingGzipFilter");
    registration.setOrder(1);
    return registration;
  }

  /**
   * Indica que el contenido está codificado en gzip y fija el tipo JavaScript,
   * que por la extensión {@code .gz} se serviría como {@code application/gzip}.
   */
  public static class ContentEncodingGzipFilter implements Filter {

    /**
     * Añade la codificación gzip a la respuesta y la entrega a la cadena con el
     * tipo de contenido fijado a JavaScript.
     *
     * @param request  petición
     * @param response respuesta
     * @param chain    resto de la cadena de filtros
     * @throws IOException      si falla la escritura de la respuesta
     * @throws ServletException si falla el procesamiento de la petición
     */
    @Override
    public void doFilter(ServletRequest request,
        ServletResponse response,
        FilterChain chain) throws IOException, ServletException {
      RespuestaJavaScript respuesta = new RespuestaJavaScript((HttpServletResponse) response);
      respuesta.addHeader(HttpHeaders.CONTENT_ENCODING, "gzip");
      respuesta.setContentType(TIPO_JAVASCRIPT);
      chain.doFilter(request, respuesta);
    }
  }

  /**
   * Respuesta cuyo tipo de contenido es siempre JavaScript, aunque los siguientes
   * de la cadena intenten cambiarlo.
   */
  static class RespuestaJavaScript extends HttpServletResponseWrapper {

    RespuestaJavaScript(HttpServletResponse response) {
      super(response);
    }

    @Override
    public void setContentType(String type) {
      super.setContentType(TIPO_JAVASCRIPT);
    }

    @Override
    public void setHeader(String name,
        String value) {
      super.setHeader(name, esTipoDeContenido(name) ? TIPO_JAVASCRIPT : value);
    }

    @Override
    public void addHeader(String name,
        String value) {
      if (esTipoDeContenido(name)) {
        super.setHeader(name, TIPO_JAVASCRIPT);
      } else {
        super.addHeader(name, value);
      }
    }

    private static boolean esTipoDeContenido(String name) {
      return HttpHeaders.CONTENT_TYPE.equalsIgnoreCase(name);
    }
  }
}
