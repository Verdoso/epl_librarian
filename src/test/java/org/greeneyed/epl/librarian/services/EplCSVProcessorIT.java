package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.HashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.greeneyed.epl.librarian.services.EplCSVProcessor.LibroCSV;
import org.greeneyed.epl.librarian.services.EplCSVProcessor.UpdateSpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.Environment;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Tests de integración de {@link EplCSVProcessor} con ficheros ZIP y de backup
 * reales en un directorio temporal (modo superportable).
 */
class EplCSVProcessorIT {

  private static final String USER_DIR = "user.dir";
  private static final LocalDateTime FECHA_FICHERO = LocalDateTime.of(2024, 1, 15, 10, 30, 0);
  private static final String CABECERA = "id,titulo,autor,generos,coleccion,volumen,anyo,sinopsis,paginas,revision,idioma,publicado,estado,"
      + "valoracion,votos,magnet,portada\n";
  private static final String LIBRO_1 = "\"1\",\"El nombre del viento\",\"Patrick Rothfuss\",\"Fantasía,Novela\",\"Crónica del asesino de reyes\","
      + "\"1.0\",\"2007\",\"Sinopsis\",\"880\",\"1.0\",\"Español\",\"01-03-2007\",\"Completo\",\"8.5\",\"100\",\"abc\",\"https://i.imgur.com/xyz.jpg\"\n";
  private static final String LIBRO_2 = "\"2\",\"Good Omens\",\"Terry Pratchett & Neil Gaiman\",\"Humor\",\"\",\"0\",\"1990\",\"Sinopsis\",\"300\","
      + "\"1.1\",\"Inglés\",\"10-05-1990\",\"Completo\",\"9\",\"50\",\"def, ghi\",\"https://example.org/portada.png\"\n";

  @TempDir
  Path directorioTemporal;

  private String userDirOriginal;

  private EplCSVProcessor eplCSVProcessor;

  @BeforeEach
  void setUp() {
    userDirOriginal = System.getProperty(USER_DIR);
    System.setProperty(USER_DIR, directorioTemporal.toString());
    eplCSVProcessor = new EplCSVProcessor();
    eplCSVProcessor.setEnvironment(mock(Environment.class));
    ReflectionTestUtils.setField(eplCSVProcessor, "superPortable", true);
  }

  @AfterEach
  void tearDown() {
    System.setProperty(USER_DIR, userDirOriginal);
  }

  private static byte[] creaZip(String contenidoCsv) throws IOException {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
      ZipEntry entrada = new ZipEntry("csv_full_imgs.csv");
      entrada.setLastModifiedTime(FileTime.from(FECHA_FICHERO.atZone(ZoneId.systemDefault())
          .toInstant()));
      zip.putNextEntry(entrada);
      zip.write(contenidoCsv.getBytes(StandardCharsets.UTF_8));
      zip.closeEntry();
    }
    return bytes.toByteArray();
  }

  @Test
  void procesarEplCSV_zipValido_devuelveLibrosYFechaDelFichero() throws IOException {
    UpdateSpec updateSpec = eplCSVProcessor.procesarEplCSV(new ByteArrayInputStream(creaZip(CABECERA + LIBRO_1 + LIBRO_2)));

    assertThat(updateSpec.isNewData()).as("Los datos procesados del ZIP son nuevos")
        .isTrue();
    assertThat(updateSpec.getFechaActualizacion()).as("La fecha de actualización debe ser la del fichero comprimido")
        .isEqualTo(FECHA_FICHERO);
    assertThat(updateSpec.getLibroCSVs()).as("Se deben leer todos los libros saltando la cabecera")
        .hasSize(2);
    LibroCSV primero = updateSpec.getLibroCSVs()
        .get(0);
    assertThat(primero.getTitulo()).as("Título del primer libro")
        .isEqualTo("El nombre del viento");
    assertThat(primero.getGeneros()).as("Géneros del primer libro")
        .isEqualTo("Fantasía,Novela");
    assertThat(primero.getFechaPublicacion()).as("Fecha de publicación del primer libro")
        .isEqualTo(LocalDate.of(2007, 3, 1));
    assertThat(primero.getPortada()).as("Portada del primer libro")
        .isEqualTo("xyz");
  }

  @Test
  void procesarEplCSV_portadaConComillasDobles_corrigeCsvRoto() throws IOException {
    String libroRoto = LIBRO_1.replace("xyz.jpg\"", "xyz.jpg\"\"");

    UpdateSpec updateSpec = eplCSVProcessor.procesarEplCSV(new ByteArrayInputStream(creaZip(CABECERA + libroRoto + LIBRO_2)));

    assertThat(updateSpec.getLibroCSVs()).as("El CSV con comillas duplicadas después de .jpg se debe corregir")
        .hasSize(2);
  }

  @Test
  void procesarEplCSV_entradaNula_devuelveEspecificacionVacia() {
    assertThat(eplCSVProcessor.procesarEplCSV(null)).as("Sin entrada no hay datos")
        .isSameAs(UpdateSpec.NO_SPEC);
  }

  @Test
  void procesarEplCSV_entradaNoZip_devuelveEspecificacionVacia() {
    UpdateSpec updateSpec = eplCSVProcessor
        .procesarEplCSV(new ByteArrayInputStream("<html>Servidor sobrecargado</html>".getBytes(StandardCharsets.UTF_8)));

    assertThat(updateSpec.isEmpty()).as("Una respuesta HTML no debe producir datos")
        .isTrue();
  }

  @Test
  void processBackup_trasProcesarZip_recuperaLibrosDelBackup() throws IOException {
    eplCSVProcessor.procesarEplCSV(new ByteArrayInputStream(creaZip(CABECERA + LIBRO_1 + LIBRO_2)));

    UpdateSpec backup = eplCSVProcessor.processBackup();

    assertThat(backup.isNewData()).as("Los datos del backup no son nuevos")
        .isFalse();
    assertThat(backup.getLibroCSVs()).extracting(LibroCSV::getId)
        .as("El backup debe contener los mismos libros")
        .containsExactly(1, 2);
    assertThat(backup.getFechaActualizacion()).as("La fecha del backup debe ser la del fichero original")
        .isEqualTo(FECHA_FICHERO);
  }

  @Test
  void processBackup_backupConClaseNoPermitida_rechazaElBackup() throws IOException {
    Path directorioTmp = Files.createDirectories(directorioTemporal.resolve("tmp"));
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setId(1);
    libroCSV.setVolumen(BigDecimal.ONE);
    try (ObjectOutputStream salida = new ObjectOutputStream(Files.newOutputStream(directorioTmp.resolve("Libros1." + 1L + ".epl_bck")))) {
      salida.writeObject(libroCSV);
      salida.writeObject(new Date());
    }

    UpdateSpec backup = eplCSVProcessor.processBackup();

    assertThat(backup.isEmpty()).as("Un backup con clases no permitidas se debe descartar entero")
        .isTrue();
  }

  @Test
  void filtroBackup_clasesDelBackup_lasAdmiteYNingunaOtra() {
    assertThat(EplCSVProcessor.FILTRO_BACKUP.checkInput(new FiltroDePrueba(LibroCSV.class))).as("LibroCSV se debe admitir")
        .isEqualTo(ObjectInputFilter.Status.ALLOWED);
    assertThat(EplCSVProcessor.FILTRO_BACKUP.checkInput(new FiltroDePrueba(BigDecimal.class))).as("BigDecimal se debe admitir")
        .isEqualTo(ObjectInputFilter.Status.ALLOWED);
    assertThat(EplCSVProcessor.FILTRO_BACKUP.checkInput(new FiltroDePrueba(HashMap.class))).as("Otras clases se deben rechazar")
        .isEqualTo(ObjectInputFilter.Status.REJECTED);
  }

  private record FiltroDePrueba(Class<?> serialClass) implements ObjectInputFilter.FilterInfo {
    @Override
    public long arrayLength() {
      return -1;
    }

    @Override
    public long depth() {
      return 1;
    }

    @Override
    public long references() {
      return 0;
    }

    @Override
    public long streamBytes() {
      return 0;
    }
  }

  @Test
  void processBackup_sinBackups_devuelveEspecificacionVacia() {
    assertThat(eplCSVProcessor.processBackup()).as("Sin backups no hay datos")
        .isSameAs(UpdateSpec.NO_SPEC);
  }

  @Test
  void updateFromEPLManual_ficheroManualPresente_procesaFichero() throws IOException {
    Path directorioTmp = Files.createDirectories(directorioTemporal.resolve("tmp"));
    Files.write(directorioTmp.resolve("epublibre_csv.zip"), creaZip(CABECERA + LIBRO_1));

    UpdateSpec updateSpec = eplCSVProcessor.updateFromEPLManual();

    assertThat(updateSpec.getLibroCSVs()).as("Se debe procesar la descarga manual")
        .hasSize(1);
  }

  @Test
  void updateFromEPLManual_sinFicheroManual_devuelveEspecificacionVacia() {
    assertThat(eplCSVProcessor.updateFromEPLManual()).as("Sin descarga manual no hay datos")
        .isSameAs(UpdateSpec.NO_SPEC);
  }
}
