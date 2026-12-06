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
 * Tests unitaris de {@link ProteccioCsrfInterceptor}.
 */
class ProteccioCsrfInterceptorTest {

  private final ProteccioCsrfInterceptor interceptor = new ProteccioCsrfInterceptor();

  private HttpServletRequest request;
  private HttpServletResponse response;

  @BeforeEach
  void setUp() {
    request = mock(HttpServletRequest.class);
    response = mock(HttpServletResponse.class);
  }

  @ParameterizedTest
  @ValueSource(strings = { "GET", "HEAD", "OPTIONS" })
  void preHandle_metodeSegurSenseCapcalera_permetPeticio(String metode) {
    when(request.getMethod()).thenReturn(metode);

    assertThat(interceptor.preHandle(request, response, new Object())).as("Els mètodes segurs no necessiten la capçalera")
        .isTrue();
    verify(response, never()).setStatus(403);
  }

  @ParameterizedTest
  @ValueSource(strings = { "POST", "PUT", "DELETE", "PATCH" })
  void preHandle_metodeQueModificaSenseCapcalera_rebutjaAmb403(String metode) {
    when(request.getMethod()).thenReturn(metode);

    assertThat(interceptor.preHandle(request, response, new Object())).as("Sense capçalera la petició s'ha d'aturar")
        .isFalse();
    verify(response).setStatus(403);
  }

  @Test
  void preHandle_postAmbCapcaleraCorrecta_permetPeticio() {
    when(request.getMethod()).thenReturn("POST");
    when(request.getHeader(ProteccioCsrfInterceptor.CAPCALERA)).thenReturn(ProteccioCsrfInterceptor.VALOR_ESPERAT);

    assertThat(interceptor.preHandle(request, response, new Object())).as("Amb la capçalera la petició ha de continuar")
        .isTrue();
  }

  @Test
  void preHandle_postAmbValorIncorrecte_rebutjaAmb403() {
    when(request.getMethod()).thenReturn("POST");
    when(request.getHeader(ProteccioCsrfInterceptor.CAPCALERA)).thenReturn("altre");

    assertThat(interceptor.preHandle(request, response, new Object())).as("Un valor de capçalera diferent s'ha de rebutjar")
        .isFalse();
    verify(response).setStatus(403);
  }
}
