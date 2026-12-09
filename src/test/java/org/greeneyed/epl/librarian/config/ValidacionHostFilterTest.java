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
 * Tests unitarios de {@link ValidacionHostFilter}.
 */
class ValidacionHostFilterTest {

  private final ValidacionHostFilter filtroLocal = new ValidacionHostFilter(List.of("localhost", " 127.0.0.1 ", "[::1]"));

  @ParameterizedTest
  @ValueSource(strings = { "localhost", "localhost:7070", "LOCALHOST:7070", "127.0.0.1", "127.0.0.1:8080", "[::1]", "[::1]:7070" })
  void esPermitido_hostLocal_devuelveCierto(String host) {
    assertThat(filtroLocal.esPermitido(host)).as("El host local %s se debe admitir", host)
        .isTrue();
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = { "atacante.example.com", "atacante.example.com:7070", "localhost.atacante.com", "127.0.0.1.nip.io:7070",
      "192.168.1.10:7070", "[::2]:7070", "localhost." })
  void esPermitido_hostNoLocal_devuelveFalso(String host) {
    assertThat(filtroLocal.esPermitido(host)).as("El host %s se debe rechazar", host)
        .isFalse();
  }

  @Test
  void esPermitido_cualquierHost_admiteTodos() {
    ValidacionHostFilter filtro = new ValidacionHostFilter(List.of(ValidacionHostFilter.CUALQUIER_HOST));

    assertThat(filtro.esPermitido("nas.local:7070")).as("Con '*' se debe admitir cualquier host")
        .isTrue();
    assertThat(filtro.esPermitido(null)).as("Con '*' se admite incluso sin cabecera")
        .isTrue();
  }

  @Test
  void doFilter_hostPermitido_continuaLaCadena() throws Exception {
    HttpServletRequest request = mock(HttpServletRequest.class);
    HttpServletResponse response = mock(HttpServletResponse.class);
    FilterChain cadena = mock(FilterChain.class);
    when(request.getHeader("Host")).thenReturn("localhost:7070");

    filtroLocal.doFilter(request, response, cadena);

    verify(cadena).doFilter(request, response);
    verify(response, never()).sendError(403, "Host no permitido");
  }

  @Test
  void doFilter_hostNoPermitido_responde403SinContinuar() throws Exception {
    HttpServletRequest request = mock(HttpServletRequest.class);
    HttpServletResponse response = mock(HttpServletResponse.class);
    FilterChain cadena = mock(FilterChain.class);
    when(request.getHeader("Host")).thenReturn("atacante.example.com:7070");

    filtroLocal.doFilter(request, response, cadena);

    verify(response).sendError(403, "Host no permitido");
    verify(cadena, never()).doFilter(request, response);
  }
}
