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
 * Tests d'integració de {@link EplCSVProcessor} amb fitxers ZIP i de backup
 * reals en un directori temporal (mode superportable).
 */
class EplCSVProcessorIT {

  private static final String USER_DIR = "user.dir";
  private static final LocalDateTime DATA_FITXER = LocalDateTime.of(2024, 1, 15, 10, 30, 0);
  private static final String CAPCALERA = "id,titulo,autor,generos,coleccion,volumen,anyo,sinopsis,paginas,revision,idioma,publicado,estado,"
      + "valoracion,votos,magnet,portada\n";
  private static final String LLIBRE_1 = "\"1\",\"El nombre del viento\",\"Patrick Rothfuss\",\"Fantasía,Novela\",\"Crónica del asesino de reyes\","
      + "\"1.0\",\"2007\",\"Sinopsi\",\"880\",\"1.0\",\"Español\",\"01-03-2007\",\"Completo\",\"8.5\",\"100\",\"abc\",\"https://i.imgur.com/xyz.jpg\"\n";
  private static final String LLIBRE_2 = "\"2\",\"Good Omens\",\"Terry Pratchett & Neil Gaiman\",\"Humor\",\"\",\"0\",\"1990\",\"Sinopsi\",\"300\","
      + "\"1.1\",\"Inglés\",\"10-05-1990\",\"Completo\",\"9\",\"50\",\"def, ghi\",\"https://example.org/portada.png\"\n";

  @TempDir
  Path directoriTemporal;

  private String userDirOriginal;

  private EplCSVProcessor eplCSVProcessor;

  @BeforeEach
  void setUp() {
    userDirOriginal = System.getProperty(USER_DIR);
    System.setProperty(USER_DIR, directoriTemporal.toString());
    eplCSVProcessor = new EplCSVProcessor();
    eplCSVProcessor.setEnvironment(mock(Environment.class));
    ReflectionTestUtils.setField(eplCSVProcessor, "superPortable", true);
  }

  @AfterEach
  void tearDown() {
    System.setProperty(USER_DIR, userDirOriginal);
  }

  private static byte[] creaZip(String contingutCsv) throws IOException {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
      ZipEntry entrada = new ZipEntry("csv_full_imgs.csv");
      entrada.setLastModifiedTime(FileTime.from(DATA_FITXER.atZone(ZoneId.systemDefault())
          .toInstant()));
      zip.putNextEntry(entrada);
      zip.write(contingutCsv.getBytes(StandardCharsets.UTF_8));
      zip.closeEntry();
    }
    return bytes.toByteArray();
  }

  @Test
  void procesarEplCSV_zipValid_retornaLlibresIDataDelFitxer() throws IOException {
    UpdateSpec updateSpec = eplCSVProcessor.procesarEplCSV(new ByteArrayInputStream(creaZip(CAPCALERA + LLIBRE_1 + LLIBRE_2)));

    assertThat(updateSpec.isNewData()).as("Les dades processades del ZIP són noves")
        .isTrue();
    assertThat(updateSpec.getFechaActualizacion()).as("La data d'actualització ha de ser la del fitxer comprimit")
        .isEqualTo(DATA_FITXER);
    assertThat(updateSpec.getLibroCSVs()).as("S'han de llegir tots els llibres saltant la capçalera")
        .hasSize(2);
    LibroCSV primer = updateSpec.getLibroCSVs()
        .get(0);
    assertThat(primer.getTitulo()).as("Títol del primer llibre")
        .isEqualTo("El nombre del viento");
    assertThat(primer.getGeneros()).as("Gèneres del primer llibre")
        .isEqualTo("Fantasía,Novela");
    assertThat(primer.getFechaPublicacion()).as("Data de publicació del primer llibre")
        .isEqualTo(LocalDate.of(2007, 3, 1));
    assertThat(primer.getPortada()).as("Portada del primer llibre")
        .isEqualTo("xyz");
  }

  @Test
  void procesarEplCSV_portadaAmbCometesDobles_corregeixCsvTrencat() throws IOException {
    String llibreTrencat = LLIBRE_1.replace("xyz.jpg\"", "xyz.jpg\"\"");

    UpdateSpec updateSpec = eplCSVProcessor.procesarEplCSV(new ByteArrayInputStream(creaZip(CAPCALERA + llibreTrencat + LLIBRE_2)));

    assertThat(updateSpec.getLibroCSVs()).as("El CSV amb cometes duplicades després de .jpg s'ha de corregir")
        .hasSize(2);
  }

  @Test
  void procesarEplCSV_entradaNula_retornaEspecificacioBuida() {
    assertThat(eplCSVProcessor.procesarEplCSV(null)).as("Sense entrada no hi ha dades")
        .isSameAs(UpdateSpec.NO_SPEC);
  }

  @Test
  void procesarEplCSV_entradaNoZip_retornaEspecificacioBuida() {
    UpdateSpec updateSpec = eplCSVProcessor
        .procesarEplCSV(new ByteArrayInputStream("<html>Servidor sobrecargado</html>".getBytes(StandardCharsets.UTF_8)));

    assertThat(updateSpec.isEmpty()).as("Una resposta HTML no ha de produir dades")
        .isTrue();
  }

  @Test
  void processBackup_despresDeProcessarZip_recuperaLlibresDelBackup() throws IOException {
    eplCSVProcessor.procesarEplCSV(new ByteArrayInputStream(creaZip(CAPCALERA + LLIBRE_1 + LLIBRE_2)));

    UpdateSpec backup = eplCSVProcessor.processBackup();

    assertThat(backup.isNewData()).as("Les dades del backup no són noves")
        .isFalse();
    assertThat(backup.getLibroCSVs()).extracting(LibroCSV::getId)
        .as("El backup ha de contenir els mateixos llibres")
        .containsExactly(1, 2);
    assertThat(backup.getFechaActualizacion()).as("La data del backup ha de ser la del fitxer original")
        .isEqualTo(DATA_FITXER);
  }

  @Test
  void processBackup_backupAmbClasseNoPermesa_rebutjaElBackup() throws IOException {
    Path directoriTmp = Files.createDirectories(directoriTemporal.resolve("tmp"));
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setId(1);
    libroCSV.setVolumen(BigDecimal.ONE);
    try (ObjectOutputStream sortida = new ObjectOutputStream(Files.newOutputStream(directoriTmp.resolve("Libros1." + 1L + ".epl_bck")))) {
      sortida.writeObject(libroCSV);
      sortida.writeObject(new Date());
    }

    UpdateSpec backup = eplCSVProcessor.processBackup();

    assertThat(backup.isEmpty()).as("Un backup amb classes no permeses s'ha de descartar sencer")
        .isTrue();
  }

  @Test
  void filtroBackup_classesDelBackup_lesAdmetINoneAltres() {
    assertThat(EplCSVProcessor.FILTRO_BACKUP.checkInput(new FiltreDeProva(LibroCSV.class))).as("LibroCSV s'ha d'admetre")
        .isEqualTo(ObjectInputFilter.Status.ALLOWED);
    assertThat(EplCSVProcessor.FILTRO_BACKUP.checkInput(new FiltreDeProva(BigDecimal.class))).as("BigDecimal s'ha d'admetre")
        .isEqualTo(ObjectInputFilter.Status.ALLOWED);
    assertThat(EplCSVProcessor.FILTRO_BACKUP.checkInput(new FiltreDeProva(HashMap.class))).as("Altres classes s'han de rebutjar")
        .isEqualTo(ObjectInputFilter.Status.REJECTED);
  }

  private record FiltreDeProva(Class<?> serialClass) implements ObjectInputFilter.FilterInfo {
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
  void processBackup_senseBackups_retornaEspecificacioBuida() {
    assertThat(eplCSVProcessor.processBackup()).as("Sense backups no hi ha dades")
        .isSameAs(UpdateSpec.NO_SPEC);
  }

  @Test
  void updateFromEPLManual_fitxerManualPresent_processaFitxer() throws IOException {
    Path directoriTmp = Files.createDirectories(directoriTemporal.resolve("tmp"));
    Files.write(directoriTmp.resolve("epublibre_csv.zip"), creaZip(CAPCALERA + LLIBRE_1));

    UpdateSpec updateSpec = eplCSVProcessor.updateFromEPLManual();

    assertThat(updateSpec.getLibroCSVs()).as("S'ha de processar la descàrrega manual")
        .hasSize(1);
  }

  @Test
  void updateFromEPLManual_senseFitxerManual_retornaEspecificacioBuida() {
    assertThat(eplCSVProcessor.updateFromEPLManual()).as("Sense descàrrega manual no hi ha dades")
        .isSameAs(UpdateSpec.NO_SPEC);
  }
}
