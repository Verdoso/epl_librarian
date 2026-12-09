package org.greeneyed.epl.librarian.config;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.HttpServletResponse;

import org.greeneyed.epl.librarian.config.GzzipedJavaScriptServletConfiguration.ContentEncodingGzipFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * Tests unitarios del filtro que sirve el JavaScript precomprimido.
 */
class GzzipedJavaScriptServletConfigurationTest {

  @Test
  void doFilter_recursoQueFijaTipoGzip_respondeJavaScriptCodificadoEnGzip() throws Exception {
    MockHttpServletResponse respuesta = new MockHttpServletResponse();

    new ContentEncodingGzipFilter().doFilter(new MockHttpServletRequest("GET", "/librarian/dist/main_build.js.gz"), respuesta, (peticion,
        respuestaFiltrada) -> respuestaFiltrada.setContentType("application/gzip"));

    assertThat(respuesta.getContentType()).as("El tipo ha de ser JavaScript aunque el gestor de recursos lo deduzca de la extensión .gz")
        .isEqualTo(GzzipedJavaScriptServletConfiguration.TIPO_JAVASCRIPT);
    assertThat(respuesta.getHeader("Content-Encoding")).as("El contenido se ha de marcar como codificado en gzip")
        .isEqualTo("gzip");
  }

  @Test
  void doFilter_recursoQueFijaTipoPorCabecera_mantieneJavaScript() throws Exception {
    MockHttpServletResponse respuesta = new MockHttpServletResponse();

    new ContentEncodingGzipFilter().doFilter(new MockHttpServletRequest(), respuesta, (peticion,
        respuestaFiltrada) -> ((HttpServletResponse) respuestaFiltrada).addHeader("Content-Type", "application/gzip"));

    assertThat(respuesta.getHeaders("Content-Type")).as("La cabecera de tipo no se puede sustituir ni duplicar")
        .containsExactly(GzzipedJavaScriptServletConfiguration.TIPO_JAVASCRIPT);
  }
}
