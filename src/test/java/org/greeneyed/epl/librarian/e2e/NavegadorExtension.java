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
 * Extensión JUnit 5 que gestiona el ciclo de vida de Playwright: un navegador
 * Chromium por clase de test y un contexto aislado (cookies, almacenamiento y
 * rutas) para cada test.
 * <p>
 * Bloquea cualquier petición que no vaya al servidor local, para que los tests
 * no dependan de Internet. Si un test falla, guarda la traza de Playwright y
 * una captura de pantalla en el directorio indicado por la propiedad
 * {@code e2e.directorio.trazas}. Un test también falla si la página lanza
 * excepciones JavaScript no controladas.
 * <p>
 * Propiedades de sistema: {@code e2e.headless} ({@code false} para ver el
 * navegador) y {@code e2e.slowmo} (milisegundos de espera entre acciones).
 */
@Slf4j
public class NavegadorExtension implements BeforeAllCallback, AfterAllCallback, BeforeEachCallback, AfterEachCallback {

  private static final Set<String> HOSTS_LOCALES = Set.of("localhost", "127.0.0.1");

  private Playwright playwright;
  private Browser navegador;
  private BrowserContext contexto;
  private Page pagina;
  private final List<String> erroresJavascript = new ArrayList<>();

  /**
   * Devuelve la página del navegador del test en curso.
   *
   * @return página abierta en un contexto nuevo
   */
  public Page getPagina() {
    return pagina;
  }

  @Override
  public void beforeAll(ExtensionContext contextoJUnit) {
    playwright = Playwright.create();
    navegador = playwright.chromium()
        .launch(new BrowserType.LaunchOptions().setHeadless(Boolean.parseBoolean(System.getProperty("e2e.headless", "true")))
            .setSlowMo(Double.parseDouble(System.getProperty("e2e.slowmo", "0"))));
  }

  @Override
  public void beforeEach(ExtensionContext contextoJUnit) {
    erroresJavascript.clear();
    contexto = navegador.newContext(new Browser.NewContextOptions().setLocale("es-ES")
        .setTimezoneId("Europe/Madrid")
        .setViewportSize(1600, 1000));
    contexto.tracing()
        .start(new Tracing.StartOptions().setScreenshots(true)
            .setSnapshots(true));
    contexto.route(url -> !esLocal(url), ruta -> ruta.abort());
    pagina = contexto.newPage();
    pagina.onPageError(erroresJavascript::add);
  }

  @Override
  public void afterEach(ExtensionContext contextoJUnit) {
    boolean fallido = contextoJUnit.getExecutionException()
        .isPresent();
    try {
      if (fallido) {
        guardaEvidencias(contextoJUnit);
      } else {
        contexto.tracing()
            .stop();
      }
    } finally {
      contexto.close();
    }
    if (!fallido && !erroresJavascript.isEmpty()) {
      throw new AssertionError("La página ha lanzado excepciones JavaScript no controladas: " + erroresJavascript);
    }
  }

  @Override
  public void afterAll(ExtensionContext contextoJUnit) {
    if (playwright != null) {
      playwright.close();
    }
  }

  private void guardaEvidencias(ExtensionContext contextoJUnit) {
    Path directorio = Paths.get(System.getProperty("e2e.directorio.trazas", "target/e2e-traces"));
    String nombre = contextoJUnit.getRequiredTestClass()
        .getSimpleName() + "."
        + contextoJUnit.getRequiredTestMethod()
            .getName();
    Path captura = directorio.resolve(nombre + ".png");
    Path traza = directorio.resolve(nombre + ".zip");
    pagina.screenshot(new Page.ScreenshotOptions().setPath(captura)
        .setFullPage(true));
    contexto.tracing()
        .stop(new Tracing.StopOptions().setPath(traza));
    log.warn("Test e2e fallido. Captura: {} - Traza: {}", captura.toAbsolutePath(), traza.toAbsolutePath());
  }

  private static boolean esLocal(String url) {
    String host = URI.create(url)
        .getHost();
    return host != null && HOSTS_LOCALES.contains(host);
  }
}
