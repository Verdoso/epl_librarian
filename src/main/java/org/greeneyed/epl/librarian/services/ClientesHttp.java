package org.greeneyed.epl.librarian.services;

import java.time.Duration;

import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.util.Timeout;

/**
 * Creación de los clientes HTTP con los que la aplicación descarga datos de
 * servicios externos (ePubLibre, GitHub).
 */
final class ClientesHttp {

  private ClientesHttp() {
  }

  /**
   * Crea un cliente HTTP en el que todas las esperas (obtener conexión, conectar,
   * leer y recibir la respuesta) están limitadas al tiempo indicado.
   *
   * @param tiempoMaximo tiempo máximo de cada espera
   * @return cliente HTTP, que el llamante ha de cerrar
   */
  static CloseableHttpClient conTiempoMaximo(Duration tiempoMaximo) {
    Timeout timeout = Timeout.of(tiempoMaximo);
    ConnectionConfig configuracionConexion = ConnectionConfig.custom()
        .setConnectTimeout(timeout)
        .setSocketTimeout(timeout)
        .build();
    RequestConfig configuracionPeticion = RequestConfig.custom()
        .setConnectionRequestTimeout(timeout)
        .setResponseTimeout(timeout)
        .build();
    return HttpClients.custom()
        .setConnectionManager(PoolingHttpClientConnectionManagerBuilder.create()
            .setDefaultConnectionConfig(configuracionConexion)
            .build())
        .setDefaultRequestConfig(configuracionPeticion)
        .build();
  }
}
