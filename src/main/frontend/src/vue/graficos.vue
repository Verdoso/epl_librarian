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
          <idiomas-chart />
        </b-tab-item>
    </b-tabs>    
  </section>
</template>

<script>
import generosChart from './generos-chart.vue';
import autoresChart from './autores-chart.vue';
import idiomasChart from './idiomas-chart.vue';

export default {
  components: {
    'generos-chart': generosChart,
    'autores-chart': autoresChart,
    'idiomas-chart': idiomasChart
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