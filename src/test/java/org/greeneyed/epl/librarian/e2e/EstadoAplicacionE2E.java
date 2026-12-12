package org.greeneyed.epl.librarian.e2e;

import java.util.Map;
import java.util.Set;

import org.greeneyed.epl.librarian.services.BibliotecaService;
import org.greeneyed.epl.librarian.services.PaisesAutoresRepositorio;
import org.greeneyed.epl.librarian.services.EplCSVProcessor.UpdateSpec;
import org.greeneyed.epl.librarian.services.PreferencesService;

import lombok.RequiredArgsConstructor;

/**
 * Deja la aplicación en un estado conocido antes de cada test e2e: preferencias
 * sin favoritos ni descartados, todos los filtros por defecto desmarcados, la
 * fecha base de {@link DatosPruebaE2E#FECHA_BASE} y la biblioteca de prueba
 * cargada.
 */
@RequiredArgsConstructor
public class EstadoAplicacionE2E {

  private final PreferencesService preferencesService;

  private final BibliotecaService bibliotecaService;

  private final PaisesAutoresRepositorio paisesAutoresRepositorio;

  /**
   * Restablece las preferencias, borra los países guardados de los autores y
   * vuelve a cargar la biblioteca de prueba.
   */
  public void restablece() {
    paisesAutoresRepositorio.leeTodos()
        .keySet()
        .forEach(paisesAutoresRepositorio::borra);
    restableceFavoritos();
    restableceMarcados();
    preferencesService.getDescartadosOcultos()
        .forEach(id -> preferencesService.setDescarte(id, false));
    preferencesService.setFechaBase(DatosPruebaE2E.FECHA_BASE);
    bibliotecaService.update(new UpdateSpec(DatosPruebaE2E.FECHA_ACTUALIZACION, DatosPruebaE2E.libros(), true));
  }

  /**
   * Marca autores como favoritos, como si se hubieran elegido en la interfaz.
   *
   * @param autores nombres de los autores
   */
  public void marcaAutoresFavoritos(String... autores) {
    preferencesService.actualizarAutoresPreferidos(Set.of(autores), Set.of());
    bibliotecaService.actualizaAutoresPreferidos(preferencesService.getAutoresPreferidos());
  }

  /**
   * Asigna el país a los autores indicados, como si se hubiera encontrado en
   * Wikidata.
   *
   * @param paises país de cada autor, por nombre
   */
  public void asignaPaisesAutores(Map<String, String> paises) {
    bibliotecaService.asignaPaisesAutores(paises);
  }

  /**
   * Marca idiomas como favoritos, como si se hubieran elegido en la interfaz.
   *
   * @param idiomas nombres de los idiomas
   */
  public void marcaIdiomasFavoritos(String... idiomas) {
    preferencesService.actualizarIdiomasPreferidos(Set.of(idiomas), Set.of());
    bibliotecaService.actualizaIdiomasFavoritos(preferencesService.getIdiomasPreferidos());
  }

  /**
   * Marca géneros como favoritos, como si se hubieran elegido en la interfaz.
   *
   * @param generos nombres de los géneros
   */
  public void marcaGenerosFavoritos(String... generos) {
    preferencesService.actualizarGenerosPreferidos(Set.of(generos), Set.of());
    bibliotecaService.actualizaGenerosFavoritos(preferencesService.getGenerosPreferidos());
  }

  /**
   * Descarta un libro, como si se hubiera hecho en la interfaz.
   *
   * @param idLibro identificador del libro
   */
  public void descarta(int idLibro) {
    preferencesService.setDescarte(idLibro, true);
    bibliotecaService.setDescarte(idLibro, true);
  }

  private void restableceFavoritos() {
    preferencesService.actualizarAutoresPreferidos(Set.of(), preferencesService.getAutoresPreferidos());
    preferencesService.actualizarIdiomasPreferidos(Set.of(), preferencesService.getIdiomasPreferidos());
    preferencesService.actualizarGenerosPreferidos(Set.of(), preferencesService.getGenerosPreferidos());
  }

  private void restableceMarcados() {
    preferencesService.actualizarAutoresPreferidosMarcado(Boolean.FALSE);
    preferencesService.actualizarIdiomasPreferidosMarcado(Boolean.FALSE);
    preferencesService.actualizarGenerosPreferidosMarcado(Boolean.FALSE);
    preferencesService.actualizarDescartadosOcultosMarcado(Boolean.FALSE);
    preferencesService.actualizarSoloNoEnPropiedadMarcado(Boolean.FALSE);
  }
}
