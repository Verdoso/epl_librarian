package org.greeneyed.epl.librarian.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Tests unitaris de {@link ValidacioHostFilter}.
 */
class ValidacioHostFilterTest {

  private final ValidacioHostFilter filtreLocal = new ValidacioHostFilter(List.of("localhost", " 127.0.0.1 ", "[::1]"));

  @ParameterizedTest
  @ValueSource(strings = { "localhost", "localhost:7070", "LOCALHOST:7070", "127.0.0.1", "127.0.0.1:8080", "[::1]", "[::1]:7070" })
  void esPermes_hostLocal_retornaCert(String host) {
    assertThat(filtreLocal.esPermes(host)).as("El host local %s s'ha d'admetre", host)
        .isTrue();
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = { "atacant.example.com", "atacant.example.com:7070", "localhost.atacant.com", "127.0.0.1.nip.io:7070", "192.168.1.10:7070",
      "[::2]:7070", "localhost." })
  void esPermes_hostNoLocal_retornaFals(String host) {
    assertThat(filtreLocal.esPermes(host)).as("El host %s s'ha de rebutjar", host)
        .isFalse();
  }

  @Test
  void esPermes_qualsevolHost_admetTots() {
    ValidacioHostFilter filtre = new ValidacioHostFilter(List.of(ValidacioHostFilter.QUALSEVOL_HOST));

    assertThat(filtre.esPermes("nas.local:7070")).as("Amb '*' s'ha d'admetre qualsevol host")
        .isTrue();
    assertThat(filtre.esPermes(null)).as("Amb '*' s'admet fins i tot sense capçalera")
        .isTrue();
  }

  @Test
  void doFilter_hostPermes_continuaLaCadena() throws Exception {
    HttpServletRequest request = mock(HttpServletRequest.class);
    HttpServletResponse response = mock(HttpServletResponse.class);
    FilterChain cadena = mock(FilterChain.class);
    when(request.getHeader("Host")).thenReturn("localhost:7070");

    filtreLocal.doFilter(request, response, cadena);

    verify(cadena).doFilter(request, response);
    verify(response, never()).sendError(403, "Host no permès");
  }

  @Test
  void doFilter_hostNoPermes_respon403SenseContinuar() throws Exception {
    HttpServletRequest request = mock(HttpServletRequest.class);
    HttpServletResponse response = mock(HttpServletResponse.class);
    FilterChain cadena = mock(FilterChain.class);
    when(request.getHeader("Host")).thenReturn("atacant.example.com:7070");

    filtreLocal.doFilter(request, response, cadena);

    verify(response).sendError(403, "Host no permès");
    verify(cadena, never()).doFilter(request, response);
  }
}
