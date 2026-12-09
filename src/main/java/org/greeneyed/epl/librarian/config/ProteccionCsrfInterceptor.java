package org.greeneyed.epl.librarian.config;

import java.util.Set;

import org.springframework.http.HttpStatus;
import org.jspecify.annotations.NonNull;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

/**
 * Rechaza las peticiones que modifican el estado si no llevan la cabecera
 * {@value #CABECERA}. Un formulario o una imagen de otra web no pueden añadir
 * cabeceras personalizadas, y una petición {@code fetch} de otro origen que lo
 * intente necesita una verificación CORS previa que la aplicación no autoriza.
 * Así se evita que cualquier página abierta en el navegador pueda lanzar
 * acciones contra la aplicación local.
 */
@Slf4j
public class ProteccionCsrfInterceptor implements HandlerInterceptor {

  static final String CABECERA = "X-Requested-With";
  static final String VALOR_ESPERADO = "XMLHttpRequest";

  private static final Set<String> METODOS_SEGUROS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

  /**
   * Comprueba que las peticiones que modifican el estado llevan la cabecera
   * esperada; si no, responde 403.
   *
   * @param request  petición recibida
   * @param response respuesta donde se escribe el error si se rechaza
   * @param handler  controlador destinatario
   * @return cierto si la petición puede continuar
   */
  @Override
  public boolean preHandle(@NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull Object handler) {
    boolean permitida = METODOS_SEGUROS.contains(request.getMethod()) || VALOR_ESPERADO.equals(request.getHeader(CABECERA));
    if (!permitida) {
      log.warn("Petición {} {} rechazada: falta la cabecera {}", request.getMethod(), request.getRequestURI(), CABECERA);
      response.setStatus(HttpStatus.FORBIDDEN.value());
    }
    return permitida;
  }
}
