<template>
  <section>
    <p class="control" v-if="this.$store.state.calibreIntegration">
      <b-switch v-model="calibre" @update:model-value="loadAsyncData()">Mi biblioteca calibre</b-switch>
    </p>
    <div :class="cssClasses" :style="styles">
      <Doughnut :id="chartId" :data="chartData" :options="chartOptions" :plugins="plugins" :dataset-id-key="datasetIdKey"
        :width="width" :height="height" />
    </div>
  </section>
</template>

<script>
// Gráfico circular de los elementos con más libros (idiomas, países), del catálogo o de la biblioteca de Calibre
import axios from "axios";
import { Doughnut } from 'vue-chartjs'
import Chart from 'chart.js/auto';
import ColorHash from 'color-hash'
import { EventBus } from '../event-bus';

const colorHash = new ColorHash()


export default {
  components: { Doughnut },
  props: {
    chartId: {
      type: String,
      required: true
    },
    // URL de los elementos con más libros del catálogo
    urlCatalogo: {
      type: String,
      required: true
    },
    // URL de los elementos con más libros de la biblioteca de Calibre
    urlCalibre: {
      type: String,
      required: true
    },
    porPagina: {
      type: Number,
      default: 20
    },
    datasetIdKey: {
      type: String,
      default: 'label'
    },
    width: {
      type: Number,
      default: 800
    },
    height: {
      type: Number,
      default: 500
    },
    cssClasses: {
      default: 'idiomas_doughnut',
      type: String
    },
    styles: {
      type: Object,
      default: () => { }
    },
    plugins: {
      type: Array,
      default: () => []
    }
  }
  , data() {
    return {
      calibre: false,
      chartData: {
        labels: [],
        datasets: [
          {
            data: []
            , backgroundColor: []
          }
        ]
      }
      , chartOptions: {
        responsive: false
        , aspectRatio: 5
        , maintainAspectRatio: false
        , plugins: {
          legend: {
            position: 'right'
            , labels: {
              generateLabels: ((chart) => {
                const data = chart.data;
                if (data.labels.length && data.datasets.length) {
                  const { labels: { pointStyle } } = chart.legend.options;

                  return data.labels.map((label, i) => {
                    const meta = chart.getDatasetMeta(0);
                    const style = meta.controller.getStyle(i);

                    var total = chart.config.data.datasets[0].data.reduce(function (previousValue, currentValue, currentIndex, array) {
                      return previousValue + currentValue;
                    });

                    var value = chart.config.data.datasets[0].data[i];
                    var percentage = parseFloat((value / total * 100).toFixed(2));

                    return {
                      text: label + ': ' + Intl.NumberFormat('ca').format(value) + ' (' + percentage + ' %)',
                      fillStyle: style.backgroundColor,
                      strokeStyle: style.borderColor,
                      lineWidth: style.borderWidth,
                      pointStyle: pointStyle,
                      hidden: !chart.getDataVisibility(i),

                      // Extra data used for toggling the correct item
                      index: i
                    };
                  });
                }
                return [];
              })
            }
          }
          , tooltip: {
            enabled: true,
            callbacks: {
              label: ((context) => {
                let label = context.label || '';

                if (label) {
                  label += ': ';
                }
                if (context.parsed !== null) {
                  label += Intl.NumberFormat('ca').format(context.parsed);
                }

                var dataset = context.dataset;
                var total = dataset.data.reduce(function (previousValue, currentValue, currentIndex, array) {
                  return previousValue + currentValue;
                });
                var currentValue = context.parsed;
                var percentage = parseFloat((currentValue / total * 100).toFixed(2));
                return label + ' (' + percentage + ' %)';
              })
            }
          }
        }
      }
    };
  },
  methods: {
    loadAsyncData() {
      const params = [
        `orden=POR_LIBROS`,
        `numero_pagina=1`,
        `desc=true`,
        `por_pagina=${this.porPagina}`
      ].join("&");
      let url = this.calibre ? this.urlCalibre : this.urlCatalogo;
      axios.get(`${url}?${params}`)
        .then(({ data }) => {
          // vue-chartjs solo redibuja el gráfico si recibe un objeto de datos nuevo
          const resultados = data.results;
          this.chartData = {
            labels: resultados.map(item => item.nombre),
            datasets: [{
              data: resultados.map(item => item.libros),
              backgroundColor: resultados.map(item => colorHash.hex(item.nombre))
            }]
          };
        })
        .catch(error => {
          console.error(error);
        });
    }
  },
  watch: {
  },
  mounted() {
    this.loadAsyncData();
    EventBus.$on('updatedCalibre', () => {
      if (this.calibre) {
        this.loadAsyncData();
      }
    });
    EventBus.$on('updatedData', (payload) => {
      if (payload === 'Correct') {
        this.loadAsyncData();
      }
    });
  }
};
</script>