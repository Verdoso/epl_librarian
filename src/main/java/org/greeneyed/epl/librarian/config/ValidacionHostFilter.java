package org.greeneyed.epl.librarian.config;

import java.io.IOException;
import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

/**
 * Rechaza las peticiones con una cabecera {@code Host} que no está en la lista
 * de hosts permitidos. Protege contra el <i>DNS rebinding</i>: una web
 * maliciosa que hace resolver su dominio a {@code 127.0.0.1} envía las
 * peticiones con su propio nombre en {@code Host}, de modo que se pueden
 * distinguir de las peticiones legítimas a {@code localhost}.
 */
@Slf4j
public class ValidacionHostFilter extends OncePerRequestFilter {

  /**
   * Valor que desactiva la validación y admite cualquier host.
   */
  public static final String CUALQUIER_HOST = "*";

  private final Set<String> hostsPermitidos;

  /**
   * Crea el filtro con los hosts permitidos.
   *
   * @param hostsPermitidos nombres de host admitidos (sin puerto; las direcciones
   *                        IPv6 entre corchetes), o {@value #CUALQUIER_HOST} para
   *                        admitirlos todos
   */
  public ValidacionHostFilter(Collection<String> hostsPermitidos) {
    this.hostsPermitidos = hostsPermitidos.stream()
        .map(String::trim)
        .filter(host -> !host.isEmpty())
        .map(host -> host.toLowerCase(Locale.ROOT))
        .collect(Collectors.toUnmodifiableSet());
  }

  @Override
  protected void doFilterInternal(@NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain) throws ServletException, IOException {
    String cabeceraHost = request.getHeader("Host");
    if (esPermitido(cabeceraHost)) {
      filterChain.doFilter(request, response);
    } else {
      log.warn("Petición {} {} rechazada: host no permitido '{}'", request.getMethod(), request.getRequestURI(), cabeceraHost);
      response.sendError(HttpStatus.FORBIDDEN.value(), "Host no permitido");
    }
  }

  /**
   * Indica si la cabecera {@code Host} corresponde a un host permitido.
   *
   * @param cabeceraHost valor de la cabecera {@code Host}, con o sin puerto
   * @return cierto si el host está permitido o si la validación está desactivada
   */
  boolean esPermitido(String cabeceraHost) {
    return hostsPermitidos.contains(CUALQUIER_HOST) || (cabeceraHost != null && hostsPermitidos.contains(nombreDeHost(cabeceraHost)));
  }

  private static String nombreDeHost(String cabeceraHost) {
    String host = cabeceraHost.trim()
        .toLowerCase(Locale.ROOT);
    if (host.startsWith("[")) {
      int cierre = host.indexOf(']');
      return cierre > 0 ? host.substring(0, cierre + 1) : host;
    }
    int separadorPuerto = host.lastIndexOf(':');
    return separadorPuerto >= 0 ? host.substring(0, separadorPuerto) : host;
  }
}
