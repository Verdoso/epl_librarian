<template>
  <section>
    <!-- Valores de texto: Buefy interpreta un v-model numérico como índice de pestaña -->
    <b-tabs v-model="activeTab" position="is-centered" expanded size="is-medium" type="is-boxed">
        <b-tab-item value="autores" label="Autores" icon="address-card-o" icon-pack="fa">
          <autores-chart />
        </b-tab-item>
        <b-tab-item value="generos" label="Generos" icon="sitemap" icon-pack="fa">
          <generos-chart />
        </b-tab-item>
        <b-tab-item value="idiomas" label="Idiomas" icon="flag" icon-pack="fa">
          <grafico-circular chart-id="idiomas-chart" url-catalogo="/librarian/idiomas" url-calibre="/librarian/top_idiomas_propios" />
        </b-tab-item>
        <b-tab-item value="paises" label="Países" icon="globe" icon-pack="fa">
          <grafico-circular chart-id="paises-chart" url-catalogo="/librarian/paises" url-calibre="/librarian/top_paises_propios" />
        </b-tab-item>
        <b-tab-item value="continentes" label="Continentes" icon="map" icon-pack="fa">
          <grafico-circular chart-id="continentes-chart" url-catalogo="/librarian/continentes" url-calibre="/librarian/top_continentes_propios" />
        </b-tab-item>
    </b-tabs>    
  </section>
</template>

<script>
import generosChart from './generos-chart.vue';
import autoresChart from './autores-chart.vue';
import graficoCircular from './grafico-circular.vue';

export default {
  components: {
    'generos-chart': generosChart,
    'autores-chart': autoresChart,
    'grafico-circular': graficoCircular
  },
  data() {
    return {
      activeTab: 'autores'
    };
  },
  methods: {
  },
  watch: {
  },
  mounted() {
  }
};
</script>