<script setup lang="ts">
import { ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import Button from 'primevue/button';
import InputText from 'primevue/inputtext';

defineProps<{ inputId: string }>();

const route = useRoute();
const router = useRouter();
const search = ref('');

watch(() => route.query.q, (value) => {
    search.value = typeof value === 'string' ? value : '';
}, { immediate: true });

function openCatalog() {
    const q = search.value.trim();
    return router.push({ name: 'catalog', query: q ? { q } : {} });
}
</script>

<template>
    <form class="flex min-w-0 items-center gap-2" role="search" aria-label="Katalog DigiPus" @submit.prevent="openCatalog">
        <label :for="inputId" class="sr-only">Cari di katalog</label>
        <InputText
            :id="inputId"
            v-model="search"
            class="min-w-0 flex-1"
            type="search"
            placeholder="Judul, penulis, atau ISBN"
        />
        <Button type="submit" icon="pi pi-search" aria-label="Cari di katalog" />
    </form>
</template>
