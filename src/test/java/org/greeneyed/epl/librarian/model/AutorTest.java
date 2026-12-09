package org.greeneyed.epl.librarian.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Tests unitarios de los elementos agregados {@link Autor}, {@link Genero} e
 * {@link Idioma}.
 */
class AutorTest {

  @Test
  void getNombreComparable_nombreConInicialesConsecutivas_eliminaTodasLasIniciales() {
    assertThat(Autor.getNombreComparable("George R. R. Martin")).as("Se deben eliminar todas las iniciales intermedias consecutivas")
        .isEqualTo("george martin");
    assertThat(Autor.getNombreComparable("J. R. R. Tolkien")).as("La inicial del principio se mantiene y se eliminan las intermedias")
        .isEqualTo("j. tolkien");
  }

  @Test
  void getNombreComparable_inicialFinalONombreSinIniciales_mantieneNombre() {
    assertThat(Autor.getNombreComparable("Iain M. Banks")).as("Una inicial intermedia sola se debe eliminar")
        .isEqualTo("iain banks");
    assertThat(Autor.getNombreComparable("Mercè Rodoreda")).as("Un nombre sin iniciales no se debe modificar")
        .isEqualTo("merce rodoreda");
    assertThat(Autor.getNombreComparable("Autor X.")).as("Una inicial final no es intermedia y se debe mantener")
        .isEqualTo("autor x.");
  }

  @Test
  void getNombreComparable_nombreConEspaciosRepetidos_dejaUnSoloEspacio() {
    assertThat(Autor.getNombreComparable("Mercè  Rodoreda")).as("Los espacios repetidos se deben reducir a uno")
        .isEqualTo(Autor.getNombreComparable("Mercè Rodoreda"));
    assertThat(Autor.getNombreComparable("Ursula K.  Le\tGuin")).as("Con espacios repetidos también se eliminan las iniciales intermedias")
        .isEqualTo("ursula le guin");
  }

  @Test
  void getNombreComparable_nombreConInicialIntermedia_eliminaInicial() {
    assertThat(Autor.getNombreComparable("Ursula K. Le Guin")).as("La inicial intermedia se debería eliminar")
        .isEqualTo("ursula le guin");
  }

  @Test
  void getNombreNormalizado_nombreConAcentos_devuelveNombreNormalizado() {
    assertThat(new Autor("Mercè Rodoreda", 3).getNombreNormalizado()).as("El nombre del autor se debería normalizar")
        .isEqualTo("merce rodoreda");
    assertThat(new Genero("Ficción", 3).getNombreNormalizado()).as("El nombre del género se debería normalizar")
        .isEqualTo("ficcion");
    assertThat(new Idioma("Catalán", 3).getNombreNormalizado()).as("El nombre del idioma se debería normalizar")
        .isEqualTo("catalan");
  }

  @Test
  void tieneLibros_segunNumeroDeLibros_devuelveSiTiene() {
    assertThat(new Autor("A", 1).tieneLibros()).as("Con un libro, debe tener libros")
        .isTrue();
    assertThat(new Autor("A", 0).tieneLibros()).as("Con cero libros, no debe tener libros")
        .isFalse();
    assertThat(new Genero("G", 0).tieneLibros()).as("Un género sin libros no debe tener libros")
        .isFalse();
    assertThat(new Idioma("I", 2).tieneLibros()).as("Un idioma con libros debe tener libros")
        .isTrue();
  }

  @Test
  void constructor_elementoNuevo_noEsFavoritoPorDefecto() {
    assertThat(new Autor("A", 1).getFavorito()).as("Un autor nuevo no debe ser favorito")
        .isFalse();
    assertThat(new Genero("G", 1).getFavorito()).as("Un género nuevo no debe ser favorito")
        .isFalse();
    assertThat(new Idioma("I", 1).getFavorito()).as("Un idioma nuevo no debe ser favorito")
        .isFalse();
  }

  @Test
  void equals_mismoNombreDistintosLibros_sonIguales() {
    assertThat(new Autor("A", 1)).as("La igualdad de autores solo depende del nombre")
        .isEqualTo(new Autor("A", 5));
    assertThat(new Genero("G", 1)).as("La igualdad de géneros solo depende del nombre")
        .isEqualTo(new Genero("G", 5));
    assertThat(new Idioma("I", 1)).as("La igualdad de idiomas solo depende del nombre")
        .isEqualTo(new Idioma("I", 5));
  }
}
