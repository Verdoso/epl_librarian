package org.greeneyed.epl.librarian.controller;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.NoSuchElementException;
import java.util.regex.Pattern;

import org.eclipse.jetty.http.HttpStatus;
import org.apache.commons.lang3.StringUtils;
import org.greeneyed.epl.librarian.model.Autor;
import org.greeneyed.epl.librarian.model.CambioPaisAutor;
import org.greeneyed.epl.librarian.model.DatosLibro;
import org.greeneyed.epl.librarian.model.Genero;
import org.greeneyed.epl.librarian.model.Idioma;
import org.greeneyed.epl.librarian.model.Libro;
import org.greeneyed.epl.librarian.model.LibroCalibre;
import org.greeneyed.epl.librarian.model.Pagina;
import org.greeneyed.epl.librarian.model.Pais;
import org.greeneyed.epl.librarian.model.Sumario;
import org.greeneyed.epl.librarian.services.BibliotecaService;
import org.greeneyed.epl.librarian.services.BibliotecaService.AUTOR_ORDERING;
import org.greeneyed.epl.librarian.services.BibliotecaService.BOOK_ORDERING;
import org.greeneyed.epl.librarian.services.BibliotecaService.GENERO_ORDERING;
import org.greeneyed.epl.librarian.services.BibliotecaService.IDIOMA_ORDERING;
import org.greeneyed.epl.librarian.services.DataLoaderService;
import org.greeneyed.epl.librarian.services.PaisAutorService;
import org.greeneyed.epl.librarian.services.model.BusquedaElemento;
import org.greeneyed.epl.librarian.services.model.BusquedaLibro;
import org.greeneyed.epl.librarian.services.model.BusquedaLibroCalibre;
import org.greeneyed.epl.librarian.services.model.BusquedaLibroCalibre.LIBRO_CALIBRE_ORDERING;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@Data
@RequestMapping(value = "/librarian")
@Slf4j
@RequiredArgsConstructor(onConstructor = @__({ @Autowired }))
public class LibrarianAPIController {

  private static final String ERROR_DETALLADO = "Error detallado";
  private static final String DEFAULT_PAGINA = "1";
  private static final String DEFAULT_ORDER = "POR_TITULO";
  private static final String DEFAULT_ORDER_AUTOR = "POR_AUTOR";
  private static final String DEFAULT_ORDER_GENERO = "POR_GENERO";
  private static final String DEFAULT_ORDER_IDIOMA = "POR_IDIOMA";
  private static final int LONGITUD_MAXIMA_NOMBRE_AUTOR = 500;
  private static final Pattern FORMATO_UUID = Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

  private final BibliotecaService bibliotecaService;
  private final DataLoaderService dataLoaderService;
  private final PaisAutorService paisAutorService;
  private final ApplicationContext applicationContext;

  @GetMapping(value = "/sumario")
  public ResponseEntity<Sumario> sumario() {
    return ResponseEntity.ok(bibliotecaService.getSumario());
  }

  @PostMapping(value = "/updateCalibre")
  public ResponseEntity<String> updateCalibre() {
    bibliotecaService.updateCalibre(true);
    return ResponseEntity.ok("OK");
  }

  @PostMapping(value = "/updateData")
  public ResponseEntity<String> updateData() {
    try {
      boolean newData = dataLoaderService.loadData();
      if (newData) {
        return ResponseEntity.ok("OK");
      } else {
        return ResponseEntity.status(HttpStatus.NOT_MODIFIED_304)
            .build();
      }
    } catch (IOException e) {
      return ResponseEntity.internalServerError()
          .body(e.getMessage());
    }
  }

  @PostMapping(value = "/exit")
  public ResponseEntity<String> exit() {
    new Thread(() -> {
      try {
        Thread.sleep(2_000);
        log.warn("Cerrando aplicación...");
        SpringApplication.exit(applicationContext, () -> 0);
      } catch (InterruptedException e) {
        log.error("Error esperando para cerrar la app");
      }
    }).start();
    return ResponseEntity.ok("OK");
  }

  @GetMapping(value = "/libros")
  public ResponseEntity<Pagina<Libro>> paginaLibro(@RequestParam(name = "numero_pagina", defaultValue = DEFAULT_PAGINA) int numeroPagina,
      @RequestParam(name = "por_pagina", defaultValue = "10") int porPagina,
      @RequestParam(name = "desc", defaultValue = "false") boolean reversed,
      @RequestParam(name = "orden", defaultValue = DEFAULT_ORDER) BOOK_ORDERING ordering,
      @RequestParam(name = "filtro_titulo", required = false) String filtroTitulo,
      @RequestParam(name = "filtro_coleccion", required = false) String filtroColeccion,
      @RequestParam(name = "filtro_autor", required = false) String filtroAutor,
      @RequestParam(name = "filtro_idioma", required = false) String filtroIdioma,
      @RequestParam(name = "filtro_genero", required = false) String filtroGenero,
      @RequestParam(name = "favoritos_autores", required = false) boolean soloAutoresFavoritos,
      @RequestParam(name = "favoritos_idiomas", required = false) boolean soloIdiomasFavoritos,
      @RequestParam(name = "favoritos_generos", required = false) boolean soloGenerosFavoritos,
      @RequestParam(name = "solo_no_en_propiedad", required = false) Boolean soloNoEnPropiedad,
      @RequestParam(name = "ocultar_descartados", required = false) Boolean ocultarDescartados,
      @RequestParam(name = "filtro_fecha", required = false) Long filtroFechaLong) {
    validaPaginacion(numeroPagina, porPagina);
    LocalDate filtroFecha = null;
    if (filtroFechaLong != null) {
      try {
        filtroFecha = Instant.ofEpochMilli(filtroFechaLong)
            .atZone(ZoneId.systemDefault())
            .toLocalDate();
      } catch (Exception e) {
        log.error("Filtro fecha con formato incorrecto: {}", e.getMessage());
        log.trace(ERROR_DETALLADO, e);
      }
    }
    BusquedaLibro busquedaLibro = new BusquedaLibro(bibliotecaService, numeroPagina, porPagina, ordering, reversed, filtroTitulo, filtroColeccion,
        filtroAutor, filtroGenero, filtroIdioma, filtroFecha, soloAutoresFavoritos, soloIdiomasFavoritos, soloGenerosFavoritos, soloNoEnPropiedad,
        ocultarDescartados);
    log.trace("BusquedaLibro: {}", busquedaLibro);
    return ResponseEntity.ok(bibliotecaService.paginaLibros(busquedaLibro));
  }

  /**
   * Devuelve una página de los libros de la biblioteca de Calibre integrada,
   * estén o no en la biblioteca de EPL.
   *
   * @param numeroPagina         número de página, empezando por 1
   * @param porPagina            libros por página
   * @param reversed             si la ordenación es descendente
   * @param ordering             criterio de ordenación
   * @param filtroTitulo         texto que ha de contener el título
   * @param filtroColeccion      texto que ha de contener la colección
   * @param filtroAutor          texto que han de contener los autores
   * @param filtroIdioma         texto que ha de contener el idioma
   * @param filtroGenero         texto que han de contener los géneros
   * @param soloNoEnBiblioteca   si solo se devuelven los libros que no están en
   *                             la biblioteca de EPL
   * @param soloAutoresFavoritos si solo se devuelven los libros con algún autor
   *                             favorito
   * @param soloIdiomasFavoritos si solo se devuelven los libros en un idioma
   *                             favorito
   * @param soloGenerosFavoritos si solo se devuelven los libros con algún género
   *                             favorito
   * @param soloPuntuados        si solo se devuelven los libros con puntuación
   *                             propia
   * @return página de libros de Calibre
   */
  @GetMapping(value = "/calibre/libros")
  public ResponseEntity<Pagina<LibroCalibre>> paginaLibrosCalibre(
      @RequestParam(name = "numero_pagina", defaultValue = DEFAULT_PAGINA) int numeroPagina,
      @RequestParam(name = "por_pagina", defaultValue = "10") int porPagina,
      @RequestParam(name = "desc", defaultValue = "false") boolean reversed,
      @RequestParam(name = "orden", defaultValue = DEFAULT_ORDER) LIBRO_CALIBRE_ORDERING ordering,
      @RequestParam(name = "filtro_titulo", required = false) String filtroTitulo,
      @RequestParam(name = "filtro_coleccion", required = false) String filtroColeccion,
      @RequestParam(name = "filtro_autor", required = false) String filtroAutor,
      @RequestParam(name = "filtro_idioma", required = false) String filtroIdioma,
      @RequestParam(name = "filtro_genero", required = false) String filtroGenero,
      @RequestParam(name = "solo_no_en_biblioteca", required = false) boolean soloNoEnBiblioteca,
      @RequestParam(name = "favoritos_autores", required = false) boolean soloAutoresFavoritos,
      @RequestParam(name = "favoritos_idiomas", required = false) boolean soloIdiomasFavoritos,
      @RequestParam(name = "favoritos_generos", required = false) boolean soloGenerosFavoritos,
      @RequestParam(name = "solo_puntuados", required = false) boolean soloPuntuados) {
    validaPaginacion(numeroPagina, porPagina);
    BusquedaLibroCalibre busqueda = new BusquedaLibroCalibre(numeroPagina, porPagina, ordering, reversed, filtroTitulo, filtroColeccion, filtroAutor,
        filtroIdioma, filtroGenero, soloNoEnBiblioteca, soloAutoresFavoritos, soloIdiomasFavoritos, soloGenerosFavoritos, soloPuntuados);
    log.trace("BusquedaLibroCalibre: {}", busqueda);
    return ResponseEntity.ok(bibliotecaService.paginaLibrosCalibre(busqueda));
  }

  /**
   * Guarda los datos propios (puntuación y notas) de un libro de Calibre. No
   * modifica la base de datos de Calibre.
   *
   * @param uuid  identificador (uuid de Calibre) del libro
   * @param datos puntuación, de 1 a 5 o 0 para quitarla, y notas
   * @return datos guardados, o sin contenido si ya no queda ninguno
   */
  @PutMapping(value = "/calibre/libros/{uuid}/datos")
  public ResponseEntity<DatosLibro> guardaDatosLibroCalibre(@PathVariable("uuid") String uuid,
      @RequestBody DatosLibro datos) {
    validaUuid(uuid);
    try {
      DatosLibro guardados = bibliotecaService.guardaDatosLibroCalibre(uuid, datos);
      return guardados == null ? ResponseEntity.noContent()
          .build() : ResponseEntity.ok(guardados);
    } catch (NoSuchElementException e) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, e.getMessage());
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  private static void validaUuid(String uuid) {
    if (!FORMATO_UUID.matcher(uuid)
        .matches()) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "El identificador del libro no es un uuid válido");
    }
  }

  @GetMapping(value = "/top_autores_propios")
  public ResponseEntity<Pagina<Autor>> paginaAutores(@RequestParam(name = "por_pagina", defaultValue = "10") int porPagina) {
    validaPaginacion(1, porPagina);
    Pagina<Autor> topAutores = bibliotecaService.getTopAutores(porPagina);
    return ResponseEntity.ok(topAutores);
  }

  @GetMapping(value = "/top_idiomas_propios")
  public ResponseEntity<Pagina<Idioma>> paginaIdiomas(@RequestParam(name = "por_pagina", defaultValue = "10") int porPagina) {
    validaPaginacion(1, porPagina);
    Pagina<Idioma> topIdiomas = bibliotecaService.getTopIdiomas(porPagina);
    return ResponseEntity.ok(topIdiomas);
  }

  @GetMapping(value = "/top_generos_propios")
  public ResponseEntity<Pagina<Genero>> paginaGeneros(@RequestParam(name = "por_pagina", defaultValue = "10") int porPagina) {
    validaPaginacion(1, porPagina);
    Pagina<Genero> topGeneros = bibliotecaService.getTopGeneros(porPagina);
    return ResponseEntity.ok(topGeneros);
  }

  /**
   * Devuelve una página de los autores de la biblioteca y de Calibre.
   *
   * @param numeroPagina         número de página, empezando por 1
   * @param porPagina            autores por página
   * @param reversed             si la ordenación es descendente
   * @param ordering             criterio de ordenación
   * @param soloAutoresFavoritos si solo se devuelven los autores favoritos
   * @param filtroAutor          texto que ha de contener el nombre
   * @param filtroPais           texto que ha de contener el país
   * @return página de autores
   */
  @GetMapping(value = "/autores")
  public ResponseEntity<Pagina<Autor>> paginaAutores(@RequestParam(name = "numero_pagina", defaultValue = DEFAULT_PAGINA) int numeroPagina,
      @RequestParam(name = "por_pagina", defaultValue = "10") int porPagina,
      @RequestParam(name = "desc", defaultValue = "false") boolean reversed,
      @RequestParam(name = "orden", defaultValue = DEFAULT_ORDER_AUTOR) AUTOR_ORDERING ordering,
      @RequestParam(name = "favoritos_autores", required = false) boolean soloAutoresFavoritos,
      @RequestParam(name = "filtro_autor", required = false) String filtroAutor,
      @RequestParam(name = "filtro_pais", required = false) String filtroPais) {
    validaPaginacion(numeroPagina, porPagina);
    BusquedaElemento<Autor> busquedaAutor = new BusquedaElemento<>(numeroPagina, porPagina, ordering, reversed, soloAutoresFavoritos, filtroAutor,
        Autor.AUTOR_PAIS, filtroPais);
    log.trace("BusquedaAutor: {}", busquedaAutor);
    return ResponseEntity.ok(bibliotecaService.paginaAutor(busquedaAutor));
  }

  /**
   * Fija a mano el país de un autor, que la búsqueda automática ya no cambia. Un
   * país vacío lo borra, para que se vuelva a buscar.
   *
   * @param cambio nombre exacto del autor y país
   * @return nombre y país guardado, normalizado (nulo si se ha borrado)
   */
  @PutMapping(value = "/autores/pais")
  public ResponseEntity<CambioPaisAutor> fijaPaisAutor(@RequestBody CambioPaisAutor cambio) {
    if (cambio == null || StringUtils.isBlank(cambio.nombre()) || cambio.nombre()
        .length() > LONGITUD_MAXIMA_NOMBRE_AUTOR) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "El nombre del autor no es válido");
    }
    try {
      String pais = paisAutorService.fijaPaisManual(cambio.nombre(), cambio.pais());
      return ResponseEntity.ok(new CambioPaisAutor(cambio.nombre(), pais));
    } catch (NoSuchElementException e) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, e.getMessage());
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  /**
   * Devuelve los países con más libros de la biblioteca, según el país de sus
   * autores.
   *
   * @param porPagina número máximo de países
   * @return países ordenados de más a menos libros
   */
  @GetMapping(value = "/paises")
  public ResponseEntity<Pagina<Pais>> paginaPaises(@RequestParam(name = "por_pagina", defaultValue = "10") int porPagina) {
    validaPaginacion(1, porPagina);
    return ResponseEntity.ok(bibliotecaService.getPaises(porPagina, false));
  }

  /**
   * Devuelve los países con más libros de la biblioteca que están en Calibre,
   * según el país de sus autores.
   *
   * @param porPagina número máximo de países
   * @return países ordenados de más a menos libros
   */
  @GetMapping(value = "/top_paises_propios")
  public ResponseEntity<Pagina<Pais>> paginaPaisesPropios(@RequestParam(name = "por_pagina", defaultValue = "10") int porPagina) {
    validaPaginacion(1, porPagina);
    return ResponseEntity.ok(bibliotecaService.getPaises(porPagina, true));
  }

  /**
   * Devuelve los continentes con más libros de la biblioteca, según el país de
   * sus autores.
   *
   * @param porPagina número máximo de continentes
   * @return continentes ordenados de más a menos libros
   */
  @GetMapping(value = "/continentes")
  public ResponseEntity<Pagina<Pais>> paginaContinentes(@RequestParam(name = "por_pagina", defaultValue = "10") int porPagina) {
    validaPaginacion(1, porPagina);
    return ResponseEntity.ok(bibliotecaService.getContinentes(porPagina, false));
  }

  /**
   * Devuelve los continentes con más libros de la biblioteca que están en
   * Calibre, según el país de sus autores.
   *
   * @param porPagina número máximo de continentes
   * @return continentes ordenados de más a menos libros
   */
  @GetMapping(value = "/top_continentes_propios")
  public ResponseEntity<Pagina<Pais>> paginaContinentesPropios(@RequestParam(name = "por_pagina", defaultValue = "10") int porPagina) {
    validaPaginacion(1, porPagina);
    return ResponseEntity.ok(bibliotecaService.getContinentes(porPagina, true));
  }

  @GetMapping(value = "/generos")
  public ResponseEntity<Pagina<Genero>> paginaGeneros(@RequestParam(name = "numero_pagina", defaultValue = DEFAULT_PAGINA) int numeroPagina,
      @RequestParam(name = "por_pagina", defaultValue = "10") int porPagina,
      @RequestParam(name = "desc", defaultValue = "false") boolean reversed,
      @RequestParam(name = "orden", defaultValue = DEFAULT_ORDER_GENERO) GENERO_ORDERING ordering,
      @RequestParam(name = "favoritos_generos", required = false) boolean soloGenerosFavoritos,
      @RequestParam(name = "filtro_genero", required = false) String filtroGenero) {
    validaPaginacion(numeroPagina, porPagina);
    BusquedaElemento<Genero> busquedaGenero = new BusquedaElemento<>(numeroPagina, porPagina, ordering, reversed, soloGenerosFavoritos, filtroGenero);
    log.trace("BusquedaGenero: {}", busquedaGenero);
    return ResponseEntity.ok(bibliotecaService.paginaGenero(busquedaGenero));
  }

  @GetMapping(value = "/idiomas")
  public ResponseEntity<Pagina<Idioma>> paginaIdiomas(@RequestParam(name = "numero_pagina", defaultValue = DEFAULT_PAGINA) int numeroPagina,
      @RequestParam(name = "por_pagina", defaultValue = "10") int porPagina,
      @RequestParam(name = "desc", defaultValue = "false") boolean reversed,
      @RequestParam(name = "orden", defaultValue = DEFAULT_ORDER_IDIOMA) IDIOMA_ORDERING ordering,
      @RequestParam(name = "favoritos_idiomas", required = false) boolean soloIdiomasFavoritos,
      @RequestParam(name = "filtro_idioma", required = false) String filtroIdioma) {
    validaPaginacion(numeroPagina, porPagina);
    BusquedaElemento<Idioma> busquedaIdioma = new BusquedaElemento<>(numeroPagina, porPagina, ordering, reversed, soloIdiomasFavoritos, filtroIdioma);
    log.trace("BusquedaIdioma: {}", busquedaIdioma);
    return ResponseEntity.ok(bibliotecaService.paginaIdioma(busquedaIdioma));
  }

  private static void validaPaginacion(int numeroPagina,
      int porPagina) {
    if (numeroPagina < 1 || porPagina < 1) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "numero_pagina y por_pagina deben ser mayores que cero");
    }
  }
}
