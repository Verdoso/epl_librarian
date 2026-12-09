package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests unitarios de la conversión de las notas de Calibre a texto plano y del
 * filtrado de las etiquetas ignoradas.
 */
class CalibreServiceTest {

  static Stream<Arguments> notasHtml() {
    return Stream.of(Arguments.of("<p>Hola</p>", "Hola"), Arguments.of("<div>Uno<br/>Dos</div>", "Uno\nDos"),
        Arguments.of("a &lt; b &amp;&amp; c &gt; d", "a < b && c > d"), Arguments.of("<p>  Uno  </p>\n\n\n\n<p>Dos</p>", "Uno\n\nDos"),
        Arguments.of("<script>alert(1)</script>Texto", "alert(1)Texto"));
  }

  @ParameterizedTest
  @MethodSource("notasHtml")
  void textoPlano_html_devuelveTextoSinEtiquetas(String html,
      String esperado) {
    assertThat(CalibreService.textoPlano(html)).as("Texto plano de %s", html)
        .isEqualTo(esperado);
  }

  @Test
  void textoPlano_nuloOVacio_devuelveNulo() {
    assertThat(CalibreService.textoPlano(null)).as("Sin notas")
        .isNull();
    assertThat(CalibreService.textoPlano("<p> </p>")).as("Notas sin texto")
        .isNull();
  }

  static Stream<Arguments> etiquetasConIgnoradas() {
    return Stream.of(Arguments.of("Humor,Leído,Fantasía", "Humor,Fantasía"), Arguments.of(" LEIDO , Humor ", "Humor"),
        Arguments.of("Leído,Pendiente", null), Arguments.of(null, null));
  }

  @ParameterizedTest
  @MethodSource("etiquetasConIgnoradas")
  void sinEtiquetasIgnoradas_etiquetasIgnoradas_lasQuitaSinTenerEnCuentaAcentosNiMayusculas(String etiquetas,
      String esperado) {
    assertThat(CalibreService.sinEtiquetasIgnoradas(etiquetas, Set.of("leido", "pendiente"))).as("Etiquetas restantes de %s", etiquetas)
        .isEqualTo(esperado);
  }

  @Test
  void sinEtiquetasIgnoradas_sinIgnoradas_devuelveLasEtiquetasTalCual() {
    assertThat(CalibreService.sinEtiquetasIgnoradas("Humor, Fantasía", Set.of())).as("Sin etiquetas ignoradas no se modifica nada")
        .isEqualTo("Humor, Fantasía");
  }
}
