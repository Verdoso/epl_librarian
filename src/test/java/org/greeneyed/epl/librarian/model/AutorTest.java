package org.greeneyed.epl.librarian.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Tests unitaris dels elements agregats {@link Autor}, {@link Genero} i
 * {@link Idioma}.
 */
class AutorTest {

  @Test
  void getNombreComparable_nomAmbInicialsConsecutives_eliminaTotesLesInicials() {
    assertThat(Autor.getNombreComparable("George R. R. Martin")).as("S'han d'eliminar totes les inicials intermèdies consecutives")
        .isEqualTo("george martin");
    assertThat(Autor.getNombreComparable("J. R. R. Tolkien")).as("La inicial del principi es manté i s'eliminen les intermèdies")
        .isEqualTo("j. tolkien");
  }

  @Test
  void getNombreComparable_inicialFinalONomSenseInicials_mantéNom() {
    assertThat(Autor.getNombreComparable("Iain M. Banks")).as("Una inicial intermèdia sola s'ha d'eliminar")
        .isEqualTo("iain banks");
    assertThat(Autor.getNombreComparable("Mercè Rodoreda")).as("Un nom sense inicials no s'ha de modificar")
        .isEqualTo("merce rodoreda");
    assertThat(Autor.getNombreComparable("Autor X.")).as("Una inicial final no és intermèdia i s'ha de mantenir")
        .isEqualTo("autor x.");
  }

  @Test
  void getNombreComparable_nomAmbInicialIntermedia_eliminaInicial() {
    assertThat(Autor.getNombreComparable("Ursula K. Le Guin")).as("La inicial intermèdia s'hauria d'eliminar")
        .isEqualTo("ursula le guin");
  }

  @Test
  void getNombreNormalizado_nomAmbAccents_retornaNomNormalitzat() {
    assertThat(new Autor("Mercè Rodoreda", 3).getNombreNormalizado()).as("El nom de l'autor s'hauria de normalitzar")
        .isEqualTo("merce rodoreda");
    assertThat(new Genero("Ficción", 3).getNombreNormalizado()).as("El nom del gènere s'hauria de normalitzar")
        .isEqualTo("ficcion");
    assertThat(new Idioma("Catalán", 3).getNombreNormalizado()).as("El nom de l'idioma s'hauria de normalitzar")
        .isEqualTo("catalan");
  }

  @Test
  void tieneLibros_segonsNombreDeLlibres_retornaSiEnTe() {
    assertThat(new Autor("A", 1).tieneLibros()).as("Amb un llibre, ha de tenir llibres")
        .isTrue();
    assertThat(new Autor("A", 0).tieneLibros()).as("Amb zero llibres, no ha de tenir llibres")
        .isFalse();
    assertThat(new Genero("G", 0).tieneLibros()).as("Un gènere sense llibres no ha de tenir llibres")
        .isFalse();
    assertThat(new Idioma("I", 2).tieneLibros()).as("Un idioma amb llibres ha de tenir llibres")
        .isTrue();
  }

  @Test
  void constructor_nouElement_noEsFavoritPerDefecte() {
    assertThat(new Autor("A", 1).getFavorito()).as("Un autor nou no ha de ser favorit")
        .isFalse();
    assertThat(new Genero("G", 1).getFavorito()).as("Un gènere nou no ha de ser favorit")
        .isFalse();
    assertThat(new Idioma("I", 1).getFavorito()).as("Un idioma nou no ha de ser favorit")
        .isFalse();
  }

  @Test
  void equals_mateixNomDiferentsLlibres_sonIguals() {
    assertThat(new Autor("A", 1)).as("La igualtat d'autors només depèn del nom")
        .isEqualTo(new Autor("A", 5));
    assertThat(new Genero("G", 1)).as("La igualtat de gèneres només depèn del nom")
        .isEqualTo(new Genero("G", 5));
    assertThat(new Idioma("I", 1)).as("La igualtat d'idiomes només depèn del nom")
        .isEqualTo(new Idioma("I", 5));
  }
}
