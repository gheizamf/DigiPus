<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import { RouterLink } from 'vue-router';
import Button from 'primevue/button';
import Tag from 'primevue/tag';
import { useDemoAuth } from '@/composables/useDemoAuth';
import { useNotifications } from '@/composables/useNotifications';
import '@/assets/collection-pages.css';

const { memberId } = useDemoAuth();
const { notifications, unreadCount, noticeError, markRead, markAllRead } = useNotifications();
const unreadOnly = ref(false);
const items = computed(() => unreadOnly.value ? notifications.value.filter((item) => !item.read) : notifications.value);
const formatter = new Intl.DateTimeFormat('id-ID', { dateStyle: 'long', timeStyle: 'short' });
watch(memberId, () => { unreadOnly.value = false; });
</script>

<template>
    <section v-if="memberId" class="collection-page" aria-labelledby="notification-heading">
        <header class="collection-layout-row">
            <div class="collection-heading">
                <h1 id="notification-heading">Notifikasi</h1>
                <p role="status">{{ unreadCount }} belum dibaca</p>
            </div>
            <Button type="button" label="Tandai semua dibaca" severity="secondary" outlined :disabled="!unreadCount" @click="markAllRead" />
        </header>

        <p v-if="noticeError" role="alert">{{ noticeError }}</p>
        <div class="collection-surface">
            <div class="collection-actions mb-4" role="group" aria-label="Filter notifikasi">
                <Button type="button" label="Semua" :outlined="unreadOnly" :aria-pressed="!unreadOnly" @click="unreadOnly = false" />
                <Button type="button" label="Belum dibaca" :outlined="!unreadOnly" :aria-pressed="unreadOnly" @click="unreadOnly = true" />
            </div>

            <div v-if="!items.length" class="collection-empty">
                <h2>{{ unreadOnly ? 'Tidak ada notifikasi belum dibaca' : 'Belum ada notifikasi' }}</h2>
                <p v-if="!notifications.length">Pengingat jadwal, jatuh tempo, dan giliran antrean akan muncul di sini.</p>
                <Button v-if="unreadOnly && notifications.length" type="button" label="Lihat semua" severity="secondary" outlined @click="unreadOnly = false" />
            </div>

            <ul v-else class="collection-rows" aria-label="Riwayat notifikasi">
                <li v-for="item in items" :key="item.key" class="collection-row">
                    <div class="collection-row-main">
                        <div class="flex flex-wrap items-center gap-2 mb-2">
                            <Tag :value="item.kind" severity="secondary" />
                            <Tag v-if="!item.read" value="Belum dibaca" severity="info" />
                        </div>
                        <h3>{{ item.title }}</h3>
                        <p>{{ item.detail }} <time :datetime="item.when">{{ formatter.format(new Date(item.when)) }}</time></p>
                    </div>
                    <div class="collection-actions">
                        <RouterLink :to="item.to" class="p-button p-button-sm p-button-outlined" @click="markRead(item.key)">{{ item.actionLabel }}</RouterLink>
                        <Button v-if="!item.read" type="button" size="small" severity="secondary" text label="Tandai dibaca" @click="markRead(item.key)" />
                    </div>
                </li>
            </ul>
        </div>
    </section>
</template>
