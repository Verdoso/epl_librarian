package org.greeneyed.epl.librarian.config;

import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

/**
 * Rebutja les peticions que modifiquen l'estat si no porten la capçalera
 * {@value #CAPCALERA}. Un formulari o una imatge d'una altra web no poden
 * afegir capçaleres personalitzades, i una petició {@code fetch} d'un altre
 * origen que ho intenti necessita una verificació CORS prèvia que l'aplicació
 * no autoritza. Així s'evita que qualsevol pàgina oberta al navegador pugui
 * llançar accions contra l'aplicació local.
 */
@Slf4j
public class ProteccioCsrfInterceptor implements HandlerInterceptor {

  static final String CAPCALERA = "X-Requested-With";
  static final String VALOR_ESPERAT = "XMLHttpRequest";

  private static final Set<String> METODES_SEGURS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

  /**
   * Comprova que les peticions que modifiquen l'estat porten la capçalera
   * esperada; si no, respon 403.
   *
   * @param request  petició rebuda
   * @param response resposta on s'escriu l'error si es rebutja
   * @param handler  controlador destinatari
   * @return cert si la petició pot continuar
   */
  @Override
  public boolean preHandle(@NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull Object handler) {
    boolean permesa = METODES_SEGURS.contains(request.getMethod()) || VALOR_ESPERAT.equals(request.getHeader(CAPCALERA));
    if (!permesa) {
      log.warn("Petició {} {} rebutjada: falta la capçalera {}", request.getMethod(), request.getRequestURI(), CAPCALERA);
      response.setStatus(HttpStatus.FORBIDDEN.value());
    }
    return permesa;
  }
}
