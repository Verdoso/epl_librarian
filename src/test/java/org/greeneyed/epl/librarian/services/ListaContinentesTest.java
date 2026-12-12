package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.greeneyed.epl.librarian.model.ContinentesPais;
import org.greeneyed.epl.librarian.model.EstadoContinentes;
import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.model.PaisAutor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests unitarios de {@link ListaContinentes}.
 */
class ListaContinentesTest {

  @TempDir
  Path directorio;

  private static ContinentesPais revisado(String pais,
      String... continentes) {
    return new ContinentesPais(pais, List.of(continentes), EstadoContinentes.REVISADO, null);
  }

  @Test
  void escribe_variosPaises_seLeenIgualYOrdenados() throws IOException {
    List<ContinentesPais> paises = List.of(revisado("Rusia", "Asia", "Europa"), revisado("Francia", "Europa"),
        new ContinentesPais("Rusa", List.of(), EstadoContinentes.NO_ENCONTRADO, null));
    StringWriter salida = new StringWriter();

    ListaContinentes.escribe(paises, salida);
    Map<String, ContinentesPais> leidos = ListaContinentes.lee(new StringReader(salida.toString()));

    assertThat(leidos.keySet()).as("Ordenados por país")
        .containsExactly("Francia", "Rusa", "Rusia");
    assertThat(leidos.values()).as("Los datos se conservan")
        .containsExactlyInAnyOrderElementsOf(paises);
  }

  @Test
  void lee_lineasIncorrectasYComentarios_lasDescarta() throws IOException {
    String contenido = """
        # comentario
        Francia\tEuropa\tREVISADO
        Sin estado\tEuropa
        Estado raro\tEuropa\tINVENTADO

        \tEuropa\tREVISADO
        """;

    assertThat(ListaContinentes.lee(new StringReader(contenido))).as("Solo la línea correcta")
        .containsOnlyKeys("Francia");
  }

  @Test
  void escribe_fichero_loSustituyeYSeLeeIgual() throws IOException {
    Path fichero = directorio.resolve("continentes.tsv");
    ListaContinentes.escribe(List.of(revisado("España", "Europa")), fichero);

    ListaContinentes.escribe(List.of(revisado("Japón", "Asia")), fichero);

    assertThat(ListaContinentes.lee(fichero)).as("El fichero se sustituye entero")
        .containsOnlyKeys("Japón");
  }

  @Test
  void lee_ficheroInexistente_devuelveListaVacia() throws IOException {
    assertThat(ListaContinentes.lee(directorio.resolve("no-existe.tsv"))).as("Sin fichero no hay países")
        .isEmpty();
  }

  @Test
  void entradas_recursoInexistente_devuelveListaVacia() {
    assertThat(new ListaContinentes("no-existe.tsv").entradas()).as("Sin lista no hay países")
        .isEmpty();
  }

  @Test
  void entradas_listaDistribuida_incluyeTodosLosPaisesDeLaListaInicialDeAutores() throws IOException {
    Map<String, ContinentesPais> continentes = new ListaContinentes(ListaContinentes.RECURSO).entradas();
    Map<String, PaisAutor> autores;
    try (InputStream semilla = getClass().getClassLoader()
        .getResourceAsStream(SemillaPaisesAutores.RECURSO)) {
      autores = SemillaPaisesAutores.lee(semilla);
    }

    Set<String> paises = ContinentesService.paises(autores.values()
        .stream()
        .filter(paisAutor -> paisAutor.estado() == EstadoPaisAutor.ENCONTRADO)
        .toList());

    assertThat(continentes.keySet())
        .as("Todos los países de la lista inicial deben estar en la de continentes: genérala de nuevo con GeneradorSemillaPaisesAutores")
        .containsAll(paises);
    assertThat(continentes.values()).as("La lista distribuida debe estar revisada")
        .extracting(ContinentesPais::estado)
        .containsOnly(EstadoContinentes.REVISADO);
  }
}
