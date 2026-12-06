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
 * Rebutja les peticions amb una capçalera {@code Host} que no és a la llista de
 * hosts permesos. Protegeix contra el <i>DNS rebinding</i>: una web maliciosa
 * que fa resoldre el seu domini a {@code 127.0.0.1} envia les peticions amb el
 * seu propi nom a {@code Host}, de manera que es poden distingir de les
 * peticions legítimes a {@code localhost}.
 */
@Slf4j
public class ValidacioHostFilter extends OncePerRequestFilter {

  /**
   * Valor que desactiva la validació i admet qualsevol host.
   */
  public static final String QUALSEVOL_HOST = "*";

  private final Set<String> hostsPermesos;

  /**
   * Crea el filtre amb els hosts permesos.
   *
   * @param hostsPermesos noms de host admesos (sense port; les adreces IPv6 entre
   *                      claudàtors), o {@value #QUALSEVOL_HOST} per admetre'ls
   *                      tots
   */
  public ValidacioHostFilter(Collection<String> hostsPermesos) {
    this.hostsPermesos = hostsPermesos.stream()
        .map(String::trim)
        .filter(host -> !host.isEmpty())
        .map(host -> host.toLowerCase(Locale.ROOT))
        .collect(Collectors.toUnmodifiableSet());
  }

  @Override
  protected void doFilterInternal(@NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain) throws ServletException, IOException {
    String capcaleraHost = request.getHeader("Host");
    if (esPermes(capcaleraHost)) {
      filterChain.doFilter(request, response);
    } else {
      log.warn("Petició {} {} rebutjada: host no permès '{}'", request.getMethod(), request.getRequestURI(), capcaleraHost);
      response.sendError(HttpStatus.FORBIDDEN.value(), "Host no permès");
    }
  }

  /**
   * Indica si la capçalera {@code Host} correspon a un host permès.
   *
   * @param capcaleraHost valor de la capçalera {@code Host}, amb port o sense
   * @return cert si el host és permès o si la validació està desactivada
   */
  boolean esPermes(String capcaleraHost) {
    return hostsPermesos.contains(QUALSEVOL_HOST) || (capcaleraHost != null && hostsPermesos.contains(nomDeHost(capcaleraHost)));
  }

  private static String nomDeHost(String capcaleraHost) {
    String host = capcaleraHost.trim()
        .toLowerCase(Locale.ROOT);
    if (host.startsWith("[")) {
      int tancament = host.indexOf(']');
      return tancament > 0 ? host.substring(0, tancament + 1) : host;
    }
    int separadorPort = host.lastIndexOf(':');
    return separadorPort >= 0 ? host.substring(0, separadorPort) : host;
  }
}
