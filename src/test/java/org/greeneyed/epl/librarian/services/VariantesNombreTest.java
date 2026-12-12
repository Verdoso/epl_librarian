package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;

import org.greeneyed.epl.librarian.services.VariantesNombre.Variante;
import org.junit.jupiter.api.Test;

/**
 * Tests unitarios de las variantes del nombre de un autor que se buscan en
 * Wikidata.
 */
class VariantesNombreTest {

  @Test
  void de_nombreSimple_soloElNombre() {
    assertThat(VariantesNombre.de("Isaac Asimov")).as("Sin variantes")
        .containsExactly(new Variante("Isaac Asimov", false));
  }

  @Test
  void de_dosApellidosSinY_noQuitaNada() {
    assertThat(VariantesNombre.de("Kevin James Kage")).as("No se sabe si James es nombre de pila o apellido")
        .containsExactly(new Variante("Kevin James Kage", false));
  }

  @Test
  void de_espaciosDoblesYApellidosConY_normalizaYQuitaDesdeLaY() {
    assertThat(VariantesNombre.de("Braulio Foz  y Burges")).as("Normalizado y sin el segundo apellido")
        .containsExactly(new Variante("Braulio Foz  y Burges", false), new Variante("Braulio Foz y Burges", false),
            new Variante("Braulio Foz", true));
  }

  @Test
  void normaliza_mariaAbreviada_laEscribeEntera() {
    assertThat(VariantesNombre.normaliza("Mª Isabel Sánchez")).as("Mª")
        .isEqualTo("María Isabel Sánchez");
    assertThat(VariantesNombre.normaliza("M.ª Luisa Ríos")).as("M.ª")
        .isEqualTo("María Luisa Ríos");
  }

  @Test
  void normaliza_nombreQueEmpiezaPorMa_noLoCambia() {
    assertThat(VariantesNombre.normaliza("Ma Jian")).as("Ma no es María")
        .isEqualTo("Ma Jian");
  }

  @Test
  void normaliza_inicialesJuntas_lasSepara() {
    assertThat(VariantesNombre.normaliza("J.R.R. Tolkien")).as("Iniciales como en Wikidata")
        .isEqualTo("J. R. R. Tolkien");
  }

  @Test
  void normaliza_ordenReligiosaYApostrofoTipografico_quitaLaOrdenYUsaApostrofoRecto() {
    assertThat(VariantesNombre.normaliza("Francisco García Alonso S. J.")).as("Sin la orden")
        .isEqualTo("Francisco García Alonso");
    assertThat(VariantesNombre.normaliza("Robert O’Connor")).as("Apóstrofo recto")
        .isEqualTo("Robert O'Connor");
  }

  @Test
  void sinSegundoApellido_conYAlPrincipioOEnMedio_devuelveNulo() {
    assertThat(VariantesNombre.sinSegundoApellido("Pedro y Pablo")).as("Sin apellido antes de la y")
        .isNull();
    assertThat(VariantesNombre.sinSegundoApellido("Ana Pérez y García Ruiz")).as("La y no está antes del último apellido")
        .isNull();
  }
}
