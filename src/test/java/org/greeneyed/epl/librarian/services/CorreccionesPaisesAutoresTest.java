package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.model.PaisAutor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests unitarios del registro en la lista inicial de los países fijados a mano
 * en desarrollo.
 */
class CorreccionesPaisesAutoresTest {

  private static final LocalDateTime AYER = LocalDate.of(2026, 12, 9)
      .atStartOfDay();
  private static final LocalDateTime AHORA = LocalDate.of(2026, 12, 10)
      .atStartOfDay();

  @TempDir
  Path directorio;

  private static PaisAutor encontrado(String nombre,
      String pais) {
    return new PaisAutor(nombre, "Q1", pais, EstadoPaisAutor.ENCONTRADO, AYER);
  }

  private static PaisAutor manual(String nombre,
      String pais,
      LocalDateTime fecha) {
    return new PaisAutor(nombre, null, pais, EstadoPaisAutor.MANUAL, fecha);
  }

  private static Map<String, PaisAutor> lista(PaisAutor... paises) {
    Map<String, PaisAutor> lista = new TreeMap<>();
    for (PaisAutor paisAutor : paises) {
      lista.put(paisAutor.nombre(), paisAutor);
    }
    return lista;
  }

  @Test
  void aplica_paisNuevoSobreEncontrado_loSustituyePorManualSinId() {
    Map<String, PaisAutor> lista = lista(encontrado("Mercè Rodoreda", "Francia"));

    boolean cambia = CorreccionesPaisesAutores.aplica(lista, "Mercè Rodoreda", "España", AHORA);

    assertThat(cambia).as("La lista cambia")
        .isTrue();
    assertThat(lista).as("Corrección manual sin el identificador de Wikidata del otro autor")
        .containsExactly(Map.entry("Mercè Rodoreda", manual("Mercè Rodoreda", "España", AHORA)));
  }

  @Test
  void aplica_autorQueNoEstaEnLaLista_loAnade() {
    Map<String, PaisAutor> lista = lista();

    boolean cambia = CorreccionesPaisesAutores.aplica(lista, "Autor nuevo", "Chile", AHORA);

    assertThat(cambia).as("La lista cambia")
        .isTrue();
    assertThat(lista).as("Autor añadido como manual")
        .containsExactly(Map.entry("Autor nuevo", manual("Autor nuevo", "Chile", AHORA)));
  }

  @Test
  void aplica_mismoPaisManual_noCambiaLaLista() {
    PaisAutor actual = manual("Mercè Rodoreda", "España", AYER);
    Map<String, PaisAutor> lista = lista(actual);

    boolean cambia = CorreccionesPaisesAutores.aplica(lista, "Mercè Rodoreda", "España", AHORA);

    assertThat(cambia).as("No se reescribe la lista")
        .isFalse();
    assertThat(lista).as("Se conserva la fecha original")
        .containsExactly(Map.entry("Mercè Rodoreda", actual));
  }

  @Test
  void aplica_borradoDeManual_quitaElAutorParaVolverABuscarlo() {
    Map<String, PaisAutor> lista = lista(manual("Mercè Rodoreda", "España", AYER), encontrado("Isaac Asimov", "Estados Unidos"));

    boolean cambia = CorreccionesPaisesAutores.aplica(lista, "Mercè Rodoreda", null, AHORA);

    assertThat(cambia).as("La lista cambia")
        .isTrue();
    assertThat(lista).as("Solo queda el autor encontrado")
        .containsOnlyKeys("Isaac Asimov");
  }

  @Test
  void aplica_borradoDeEncontrado_conservaElDeWikidata() {
    PaisAutor asimov = encontrado("Isaac Asimov", "Estados Unidos");
    Map<String, PaisAutor> lista = lista(asimov);

    boolean cambia = CorreccionesPaisesAutores.aplica(lista, "Isaac Asimov", null, AHORA);

    assertThat(cambia).as("No se reescribe la lista")
        .isFalse();
    assertThat(lista).as("Se conserva el país de Wikidata")
        .containsExactly(Map.entry("Isaac Asimov", asimov));
  }

  @Test
  void registra_conFichero_loActualizaConservandoElResto() throws IOException {
    Path fichero = directorio.resolve("paises-autores.tsv.gz");
    PaisAutor asimov = encontrado("Isaac Asimov", "Estados Unidos");
    SemillaPaisesAutores.escribe(List.of(asimov, encontrado("Mercè Rodoreda", "Francia")), fichero);

    new CorreccionesPaisesAutores(fichero.toString()).registra("Mercè Rodoreda", "España");

    Map<String, PaisAutor> leidas = SemillaPaisesAutores.lee(fichero);
    assertThat(leidas.get("Isaac Asimov")).as("El resto de autores no cambia")
        .isEqualTo(asimov);
    assertThat(leidas.get("Mercè Rodoreda")).as("Autor corregido")
        .extracting(PaisAutor::pais, PaisAutor::estado)
        .containsExactly("España", EstadoPaisAutor.MANUAL);
  }

  @Test
  void registra_sinFicheroConfigurado_noEscribeNada() throws IOException {
    new CorreccionesPaisesAutores(" ").registra("Mercè Rodoreda", "España");

    try (var ficheros = Files.list(directorio)) {
      assertThat(ficheros).as("Sin ficheros nuevos")
          .isEmpty();
    }
  }

  @Test
  void registra_ficheroIlegible_noLanzaExcepcion() throws IOException {
    Path fichero = directorio.resolve("corrupto.tsv.gz");
    Files.writeString(fichero, "no es gzip");

    new CorreccionesPaisesAutores(fichero.toString()).registra("Mercè Rodoreda", "España");

    assertThat(Files.readString(fichero)).as("El fichero no se toca")
        .isEqualTo("no es gzip");
  }
}
