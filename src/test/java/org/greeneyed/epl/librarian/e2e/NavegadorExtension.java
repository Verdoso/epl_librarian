package org.greeneyed.epl.librarian.e2e;

import java.net.URI;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Tracing;

import lombok.extern.slf4j.Slf4j;

/**
 * Extensió JUnit 5 que gestiona el cicle de vida de Playwright: un navegador
 * Chromium per classe de test i un context aïllat (cookies, emmagatzematge i
 * rutes) per a cada test.
 * <p>
 * Bloqueja qualsevol petició que no vagi al servidor local, perquè els tests no
 * depenguin d'Internet. Si un test falla, en desa la traça de Playwright i una
 * captura de pantalla al directori indicat per la propietat
 * {@code e2e.directori.traces}. Un test també falla si la pàgina llança
 * excepcions JavaScript no controlades.
 * <p>
 * Propietats de sistema: {@code e2e.headless} ({@code false} per veure el
 * navegador) i {@code e2e.slowmo} (mil·lisegons d'espera entre accions).
 */
@Slf4j
public class NavegadorExtension implements BeforeAllCallback, AfterAllCallback, BeforeEachCallback, AfterEachCallback {

  private static final Set<String> HOSTS_LOCALS = Set.of("localhost", "127.0.0.1");

  private Playwright playwright;
  private Browser navegador;
  private BrowserContext context;
  private Page pagina;
  private final List<String> errorsJavascript = new ArrayList<>();

  /**
   * Retorna la pàgina del navegador del test en curs.
   *
   * @return pàgina oberta en un context nou
   */
  public Page getPagina() {
    return pagina;
  }

  @Override
  public void beforeAll(ExtensionContext contextJUnit) {
    playwright = Playwright.create();
    navegador = playwright.chromium()
        .launch(new BrowserType.LaunchOptions().setHeadless(Boolean.parseBoolean(System.getProperty("e2e.headless", "true")))
            .setSlowMo(Double.parseDouble(System.getProperty("e2e.slowmo", "0"))));
  }

  @Override
  public void beforeEach(ExtensionContext contextJUnit) {
    errorsJavascript.clear();
    context = navegador.newContext(new Browser.NewContextOptions().setLocale("es-ES")
        .setTimezoneId("Europe/Madrid")
        .setViewportSize(1600, 1000));
    context.tracing()
        .start(new Tracing.StartOptions().setScreenshots(true)
            .setSnapshots(true));
    context.route(url -> !esLocal(url), ruta -> ruta.abort());
    pagina = context.newPage();
    pagina.onPageError(errorsJavascript::add);
  }

  @Override
  public void afterEach(ExtensionContext contextJUnit) {
    boolean fallat = contextJUnit.getExecutionException()
        .isPresent();
    try {
      if (fallat) {
        desaEvidencies(contextJUnit);
      } else {
        context.tracing()
            .stop();
      }
    } finally {
      context.close();
    }
    if (!fallat && !errorsJavascript.isEmpty()) {
      throw new AssertionError("La pàgina ha llançat excepcions JavaScript no controlades: " + errorsJavascript);
    }
  }

  @Override
  public void afterAll(ExtensionContext contextJUnit) {
    if (playwright != null) {
      playwright.close();
    }
  }

  private void desaEvidencies(ExtensionContext contextJUnit) {
    Path directori = Paths.get(System.getProperty("e2e.directori.traces", "target/e2e-traces"));
    String nom = contextJUnit.getRequiredTestClass()
        .getSimpleName() + "."
        + contextJUnit.getRequiredTestMethod()
            .getName();
    Path captura = directori.resolve(nom + ".png");
    Path traca = directori.resolve(nom + ".zip");
    pagina.screenshot(new Page.ScreenshotOptions().setPath(captura)
        .setFullPage(true));
    context.tracing()
        .stop(new Tracing.StopOptions().setPath(traca));
    log.warn("Test e2e fallat. Captura: {} - Traça: {}", captura.toAbsolutePath(), traca.toAbsolutePath());
  }

  private static boolean esLocal(String url) {
    String host = URI.create(url)
        .getHost();
    return host != null && HOSTS_LOCALS.contains(host);
  }
}
