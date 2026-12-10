package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.model.PaisAutor;
import org.junit.jupiter.api.Test;

/**
 * Tests unitarios de la lectura y escritura de la lista inicial de países de
 * los autores.
 */
class SemillaPaisesAutoresTest {

  private static final LocalDateTime FECHA = LocalDate.of(2026, 12, 10)
      .atStartOfDay();

  private static Map<String, PaisAutor> idaYVuelta(List<PaisAutor> paises) throws IOException {
    ByteArrayOutputStream salida = new ByteArrayOutputStream();
    SemillaPaisesAutores.escribe(paises, salida);
    return SemillaPaisesAutores.lee(new ByteArrayInputStream(salida.toByteArray()));
  }

  private static byte[] comprime(String texto) throws IOException {
    ByteArrayOutputStream salida = new ByteArrayOutputStream();
    try (GZIPOutputStream gzip = new GZIPOutputStream(salida)) {
      gzip.write(texto.getBytes(StandardCharsets.UTF_8));
    }
    return salida.toByteArray();
  }

  @Test
  void escribeYLee_variosEstados_seLeenIgual() throws IOException {
    PaisAutor asimov = new PaisAutor("Isaac Asimov", "Q34981", "Estados Unidos, Rusia Soviética", EstadoPaisAutor.ENCONTRADO, FECHA);
    PaisAutor smith = new PaisAutor("John Smith", null, null, EstadoPaisAutor.AMBIGUO, FECHA);
    PaisAutor sinPais = new PaisAutor("Autor sin país", "Q77", null, EstadoPaisAutor.NO_ENCONTRADO, FECHA);

    Map<String, PaisAutor> leidas = idaYVuelta(List.of(smith, asimov, sinPais));

    assertThat(leidas).as("Se conservan todos los campos y los nulos")
        .containsExactly(Map.entry("Autor sin país", sinPais), Map.entry("Isaac Asimov", asimov), Map.entry("John Smith", smith));
  }

  @Test
  void escribe_paisManual_noLoIncluye() throws IOException {
    Map<String, PaisAutor> leidas = idaYVuelta(List.of(new PaisAutor("Mercè Rodoreda", null, "España", EstadoPaisAutor.MANUAL, FECHA)));

    assertThat(leidas).as("Los países fijados a mano son de un usuario y no van en la lista")
        .isEmpty();
  }

  @Test
  void escribe_tabuladoresYSaltosEnLosCampos_losSustituyePorEspacios() throws IOException {
    Map<String, PaisAutor> leidas = idaYVuelta(List.of(new PaisAutor("Autor\tcon\ntabulador", null, "País", EstadoPaisAutor.ENCONTRADO, FECHA)));

    assertThat(leidas).as("El nombre no puede romper el formato")
        .containsOnlyKeys("Autor con tabulador");
  }

  @Test
  void lee_lineasMalFormadasYComentarios_lasIgnora() throws IOException {
    String contenido = """
        # comentario
        Isaac Asimov\tQ34981\tEstados Unidos\tENCONTRADO\t2026-12-10
        Faltan campos\tQ1
        Estado raro\t\t\tDESCONOCIDO\t2026-12-10
        Fecha rara\t\t\tAMBIGUO\tayer

        """;

    Map<String, PaisAutor> leidas = SemillaPaisesAutores.lee(new ByteArrayInputStream(comprime(contenido)));

    assertThat(leidas).as("Solo la línea correcta")
        .containsOnlyKeys("Isaac Asimov");
  }

  @Test
  void entradas_llamadasRepetidas_leeElRecursoUnaSolaVez() {
    SemillaPaisesAutores semilla = new SemillaPaisesAutores(SemillaPaisesAutores.RECURSO);

    assertThat(semilla.entradas()).as("La lista se lee una vez y se reutiliza")
        .isNotNull()
        .isSameAs(semilla.entradas());
  }

  @Test
  void entradas_listaDistribuida_contieneAutoresConocidos() {
    Map<String, PaisAutor> entradas = new SemillaPaisesAutores(SemillaPaisesAutores.RECURSO).entradas();

    assertThat(entradas.get("Isaac Asimov")).as("La lista distribuida incluye a los autores del catálogo")
        .isNotNull()
        .extracting(PaisAutor::estado)
        .isEqualTo(EstadoPaisAutor.ENCONTRADO);
  }

  @Test
  void entradas_recursoInexistente_devuelveListaVacia() {
    SemillaPaisesAutores semilla = new SemillaPaisesAutores("no-existe.tsv.gz");

    assertThat(semilla.entradas()).as("Sin lista inicial no hay autores")
        .isEmpty();
  }
}
