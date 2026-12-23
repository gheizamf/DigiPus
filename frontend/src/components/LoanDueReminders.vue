<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue';
import { RouterLink, useRoute } from 'vue-router';
import Button from 'primevue/button';
import { useDemoAuth } from '@/composables/useDemoAuth';
import { useNotifications } from '@/composables/useNotifications';

const route = useRoute();
const { memberId } = useDemoAuth();
const { notifications, reload, markRead } = useNotifications();
const formatter = new Intl.DateTimeFormat('id-ID', { dateStyle: 'long', timeStyle: 'short' });
const dismissed = ref<string[]>([]);
watch(memberId, () => { dismissed.value = []; });

let timer: number | undefined;
onMounted(() => {
    window.addEventListener('focus', reload);
    timer = window.setInterval(() => {
        if (document.visibilityState === 'visible') void reload();
    }, 30_000);
});
onUnmounted(() => {
    window.removeEventListener('focus', reload);
    window.clearInterval(timer);
});

const banners = computed(() => notifications.value.filter((item) =>
    !item.read && Date.parse(item.when) > Date.now() && !dismissed.value.includes(item.key)).slice(0, 3));
</script>
<template>
    <section v-if="route.name !== 'notifications'"
        class="pointer-events-none fixed inset-x-3 top-20 z-50 ml-auto max-w-md sm:right-4 sm:left-auto sm:w-full"
        aria-label="Pengingat anggota" aria-live="polite">
        <ul v-if="banners.length" class="pointer-events-auto m-0 grid max-h-[55vh] list-none gap-2 overflow-y-auto p-0">
            <li v-for="item in banners" :key="item.key" class="collection-surface shadow-lg">
                <p class="m-0 font-semibold">{{ item.title }}</p>
                <p class="mt-1">{{ item.detail }} <time :datetime="item.when">{{ formatter.format(new Date(item.when)) }}</time></p>
                <div class="collection-actions">
                    <RouterLink :to="item.to" class="underline" @click="markRead(item.key)">{{ item.actionLabel }}</RouterLink>
                    <Button type="button" size="small" text label="Tutup" :aria-label="'Tutup pengingat ' + item.title" @click="dismissed.push(item.key)" />
                </div>
            </li>
        </ul>
    </section>
</template>

<style src="@/assets/collection-pages.css"></style>
