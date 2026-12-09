package org.greeneyed.epl.librarian.services;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.apache.http.HttpEntity;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class VersionService {
  private static final String README_URL = "https://raw.githubusercontent.com/Verdoso/epl_librarian/master/README.md";

  private final PreferencesService preferencesService;

  @Getter
  private volatile String latestVersion = null;

  private static final String RELEASE_INIT_TAG = "* Release ";

  private static final String RELEASE_END_TAG = ":";

  private static final int RELEASE_INIT_TAG_LENGTH = RELEASE_INIT_TAG.length();

  private static final int TIMEOUT_HTTP_MILLIS = (int) TimeUnit.SECONDS.toMillis(50);

  @PostConstruct
  public void postConstruct() {
    if (preferencesService.skipVersionCheck()) {
      log.warn("Comprobaci\u00f3n de versi\u00f3n deshabilitada, respetando decisi\u00f3n y no comprobando GitHub.");
    } else {
      CompletableFuture.runAsync(this::findOutLatestVersion);
    }
  }

  private void findOutLatestVersion() {
    HttpGet httpget = new HttpGet(README_URL);
    RequestConfig defaultRequestConfig = RequestConfig.custom()
        .setConnectionRequestTimeout(TIMEOUT_HTTP_MILLIS)
        .setConnectTimeout(TIMEOUT_HTTP_MILLIS)
        .setSocketTimeout(TIMEOUT_HTTP_MILLIS)
        .build();
    try (CloseableHttpClient httpclient = HttpClients.custom()
        .setDefaultRequestConfig(defaultRequestConfig)
        .build();) {
      try (CloseableHttpResponse response = httpclient.execute(httpget)) {
        HttpEntity entity = response.getEntity();
        this.latestVersion = extraeVersion(EntityUtils.toString(entity));
        if (this.latestVersion != null) {
          log.info("Última versión de EPL Librarian publicada: {}", this.latestVersion);
        }
        EntityUtils.consume(entity);
      }
    } catch (IOException e) {
      log.error("Error obteniendo versión: {}", e.getMessage());
    }
  }

  /**
   * Extrae la última versión publicada del contenido del README, a partir de la
   * primera línea {@code * Release X:}.
   *
   * @param readme contenido del README
   * @return la versión encontrada, o nulo si el formato no coincide
   */
  static String extraeVersion(String readme) {
    String version = null;
    if (readme != null) {
      int release = readme.indexOf(RELEASE_INIT_TAG);
      if (release >= 0) {
        int end = readme.indexOf(RELEASE_END_TAG, release + RELEASE_INIT_TAG_LENGTH);
        if (end >= 0) {
          version = readme.substring(release + RELEASE_INIT_TAG_LENGTH, end);
        }
      }
    }
    return version;
  }

}
