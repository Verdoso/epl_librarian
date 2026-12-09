package org.greeneyed.epl.librarian.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Tests unitarios de {@link ProteccionCsrfInterceptor}.
 */
class ProteccionCsrfInterceptorTest {

  private final ProteccionCsrfInterceptor interceptor = new ProteccionCsrfInterceptor();

  private HttpServletRequest request;
  private HttpServletResponse response;

  @BeforeEach
  void setUp() {
    request = mock(HttpServletRequest.class);
    response = mock(HttpServletResponse.class);
  }

  @ParameterizedTest
  @ValueSource(strings = { "GET", "HEAD", "OPTIONS" })
  void preHandle_metodoSeguroSinCabecera_permitePeticion(String metodo) {
    when(request.getMethod()).thenReturn(metodo);

    assertThat(interceptor.preHandle(request, response, new Object())).as("Los métodos seguros no necesitan la cabecera")
        .isTrue();
    verify(response, never()).setStatus(403);
  }

  @ParameterizedTest
  @ValueSource(strings = { "POST", "PUT", "DELETE", "PATCH" })
  void preHandle_metodoQueModificaSinCabecera_rechazaCon403(String metodo) {
    when(request.getMethod()).thenReturn(metodo);

    assertThat(interceptor.preHandle(request, response, new Object())).as("Sin cabecera la petición se debe detener")
        .isFalse();
    verify(response).setStatus(403);
  }

  @Test
  void preHandle_postConCabeceraCorrecta_permitePeticion() {
    when(request.getMethod()).thenReturn("POST");
    when(request.getHeader(ProteccionCsrfInterceptor.CABECERA)).thenReturn(ProteccionCsrfInterceptor.VALOR_ESPERADO);

    assertThat(interceptor.preHandle(request, response, new Object())).as("Con la cabecera la petición debe continuar")
        .isTrue();
  }

  @Test
  void preHandle_postConValorIncorrecto_rechazaCon403() {
    when(request.getMethod()).thenReturn("POST");
    when(request.getHeader(ProteccionCsrfInterceptor.CABECERA)).thenReturn("otro");

    assertThat(interceptor.preHandle(request, response, new Object())).as("Un valor de cabecera distinto se debe rechazar")
        .isFalse();
    verify(response).setStatus(403);
  }
}
