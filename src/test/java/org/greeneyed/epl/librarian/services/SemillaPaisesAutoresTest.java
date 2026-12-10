package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.model.PaisAutor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests unitarios de la lectura y escritura de la lista inicial de países de
 * los autores.
 */
class SemillaPaisesAutoresTest {

  private static final LocalDateTime FECHA = LocalDate.of(2026, 12, 10)
      .atStartOfDay();

  @TempDir
  Path directorio;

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
  void escribe_paisManual_loIncluye() throws IOException {
    PaisAutor manual = new PaisAutor("Mercè Rodoreda", null, "España", EstadoPaisAutor.MANUAL, FECHA);

    Map<String, PaisAutor> leidas = idaYVuelta(List.of(manual));

    assertThat(leidas).as("Las correcciones hechas en desarrollo van en la lista")
        .containsExactly(Map.entry("Mercè Rodoreda", manual));
  }

  @Test
  void escribeYLee_fichero_seLeenIgualSinDejarTemporal() throws IOException {
    Path fichero = directorio.resolve("subdirectorio")
        .resolve("paises.tsv.gz");
    PaisAutor asimov = new PaisAutor("Isaac Asimov", "Q34981", "Estados Unidos", EstadoPaisAutor.ENCONTRADO, FECHA);

    SemillaPaisesAutores.escribe(List.of(asimov), fichero);

    assertThat(SemillaPaisesAutores.lee(fichero)).as("Lista leída del fichero")
        .containsExactly(Map.entry("Isaac Asimov", asimov));
    try (Stream<Path> ficheros = Files.list(fichero.getParent())) {
      assertThat(ficheros).as("Solo queda la lista")
          .containsExactly(fichero);
    }
  }

  @Test
  void lee_ficheroInexistente_devuelveListaVacia() throws IOException {
    assertThat(SemillaPaisesAutores.lee(directorio.resolve("no-existe.tsv.gz"))).as("Sin fichero")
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
