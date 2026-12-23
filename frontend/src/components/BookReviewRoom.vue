<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue';
import { RouterLink } from 'vue-router';
import Button from 'primevue/button';
import Dialog from 'primevue/dialog';
import Message from 'primevue/message';
import Textarea from 'primevue/textarea';
import { useDemoAuth } from '@/composables/useDemoAuth';
import { libraryRequest } from '@/service/digipusApi';

interface Review { id: number; author: string; body: string; createdAt: string; mine: boolean }

const COMMENT_LIMIT = 1000;
const props = defineProps<{ bookId: string }>();
const { member, memberId, isStaff } = useDemoAuth();
const draft = ref('');
const error = ref('');
const loadError = ref('');
const feedback = ref('');
const busy = ref(false);
const showDelete = ref(false);
const selectedId = ref<number | null>(null);
const scrollArea = ref<HTMLElement | null>(null);
const thread = ref<Review[]>([]);
const formatter = new Intl.DateTimeFormat('id-ID', { dateStyle: 'medium', timeStyle: 'short' });
const selection = computed(() => thread.value.find((review) => review.id === selectedId.value && review.mine));
let loadVersion = 0;

function initials(name: string) {
    return name.trim().split(/\s+/).slice(0, 2).map((part) => Array.from(part)[0] ?? '').join('').toUpperCase();
}

async function reload() {
    const version = ++loadVersion;
    try {
        const result = await libraryRequest<Review[]>('/api/books/' + encodeURIComponent(props.bookId) + '/reviews');
        if (version !== loadVersion) return;
        thread.value = result.reverse();
        loadError.value = '';
        await nextTick();
        if (scrollArea.value) scrollArea.value.scrollTop = scrollArea.value.scrollHeight;
    } catch {
        if (version === loadVersion) loadError.value = 'Komentar gagal dimuat. Muat ulang halaman.';
    }
}

watch([() => props.bookId, memberId], () => {
    thread.value = [];
    draft.value = '';
    selectedId.value = null;
    showDelete.value = false;
    error.value = '';
    feedback.value = '';
    void reload();
}, { immediate: true });

async function postComment() {
    const owner = memberId.value;
    const bookId = props.bookId;
    const body = draft.value.trim();
    if (!owner || busy.value || !body || body.length > COMMENT_LIMIT) return;
    busy.value = true;
    error.value = '';
    try {
        await libraryRequest('/api/member/books/' + encodeURIComponent(bookId) + '/reviews', 'POST', { body });
        if (owner !== memberId.value || bookId !== props.bookId) return;
        draft.value = '';
        feedback.value = 'Komentar ditambahkan.';
        await reload();
    } catch (cause) {
        error.value = cause instanceof Error ? cause.message : 'Komentar gagal dikirim.';
    } finally {
        busy.value = false;
    }
}

function askDelete(id: number) {
    selectedId.value = id;
    showDelete.value = true;
}

async function deleteComment() {
    const item = selection.value;
    if (!item || busy.value) return;
    busy.value = true;
    try {
        await libraryRequest('/api/member/reviews/' + item.id, 'DELETE');
        showDelete.value = false;
        selectedId.value = null;
        feedback.value = 'Komentar dihapus.';
        await reload();
    } catch {
        showDelete.value = false;
        loadError.value = 'Komentar gagal dihapus. Coba lagi.';
    } finally {
        busy.value = false;
    }
}
</script>
<template>
    <section class="review-room" aria-labelledby="reviews-heading">
        <header class="chat-header">
            <span class="chat-icon" aria-hidden="true"><i class="pi pi-comments"></i></span>
            <div>
                <h2 id="reviews-heading">Ruang Ulasan</h2>
                <p class="review-muted">{{ thread.length }} komentar</p>
            </div>
        </header>

        <div ref="scrollArea" class="chat-thread" role="region" aria-label="Riwayat komentar" tabindex="0">
            <p v-if="!thread.length" class="chat-empty">Belum ada komentar untuk buku ini.</p>
            <ol v-else class="chat-list">
                <li v-for="item in thread" :key="item.id" class="chat-row" :class="{ 'chat-row-own': item.mine }">
                    <span v-if="!item.mine" class="chat-avatar" aria-hidden="true">{{ initials(item.author) }}</span>
                    <div class="chat-message">
                        <div class="chat-meta">
                            <strong>{{ item.mine ? 'Kamu' : item.author }}</strong>
                            <time :datetime="item.createdAt">{{ formatter.format(new Date(item.createdAt)) }}</time>
                        </div>
                        <p class="chat-bubble">{{ item.body }}</p>
                        <Button v-if="item.mine" type="button" label="Hapus" severity="danger" text size="small"
                            :aria-label="'Hapus komentarmu pada ' + formatter.format(new Date(item.createdAt))" @click="askDelete(item.id)" />
                    </div>
                </li>
            </ol>
        </div>

        <div class="chat-composer">
            <form v-if="member" class="review-form" novalidate @submit.prevent="postComment">
                <label for="book-review-draft" class="font-semibold">Tulis komentar</label>
                <Textarea id="book-review-draft" v-model="draft" rows="2" :maxlength="COMMENT_LIMIT"
                    aria-describedby="book-review-hint" placeholder="Bagikan kesanmu tanpa spoiler" class="w-full" />
                <div class="review-actions">
                    <span id="book-review-hint" class="review-muted">{{ draft.length }}/{{ COMMENT_LIMIT }} karakter</span>
                    <Button type="submit" label="Kirim" icon="pi pi-send" size="small" :disabled="!draft.trim() || busy" />
                </div>
                <Message v-if="error" severity="error" :closable="false">{{ error }}</Message>
            </form>
            <p v-else-if="!isStaff" class="m-0 review-muted">
                <RouterLink :to="{ name: 'member-login', query: { buku: bookId } }" class="underline">Masuk sebagai anggota</RouterLink>
                untuk menulis komentar.
            </p>
            <p v-else class="m-0 review-muted">Petugas dapat membaca ulasan dari anggota.</p>

            <p v-if="loadError" role="alert" class="mt-2">{{ loadError }}</p><p v-if="feedback" role="status" class="mt-2 mb-0 review-muted">{{ feedback }}</p>
        </div>

        <Dialog v-model:visible="showDelete" modal header="Hapus komentar?" :style="{ width: 'min(28rem, calc(100vw - 2rem))' }">
            <p>Komentar ini akan hilang dari Ruang Ulasan.</p>
            <template #footer>
                <Button type="button" label="Batal" severity="secondary" outlined autofocus @click="showDelete = false" />
                <Button type="button" label="Hapus komentar" severity="danger" :disabled="!selection" @click="deleteComment" />
            </template>
        </Dialog>
    </section>
</template>

<style scoped>
.review-room { min-inline-size: 0; background: var(--surface-card); border: 1px solid var(--surface-border); border-radius: var(--content-border-radius, .75rem); }
.chat-header { display: flex; gap: .75rem; align-items: center; padding: 1rem; }
.chat-header h2 { margin: 0 0 .2rem; font-size: 1.15rem; font-weight: 650; }
.chat-icon, .chat-avatar { flex: none; display: grid; place-items: center; background: var(--surface-hover); color: var(--text-color); }
.chat-icon { inline-size: 2.4rem; block-size: 2.4rem; border-radius: .6rem; color: var(--primary-color); }
.chat-avatar { inline-size: 2rem; block-size: 2rem; border-radius: 50%; font-size: .75rem; font-weight: 650; }
.review-muted, .chat-meta time { color: var(--text-color-secondary); font-size: .85rem; margin: 0; }
.chat-thread { min-block-size: 8rem; max-block-size: min(24rem, 60vh); overflow-y: auto; padding: 1rem; border-block: 1px solid var(--surface-border); }
.chat-thread:focus-visible { outline: 2px solid var(--primary-color); outline-offset: -2px; }
.chat-empty { margin: 0; color: var(--text-color-secondary); }
.chat-list { display: grid; gap: 1rem; list-style: none; padding: 0; margin: 0; }
.chat-row { display: flex; align-items: flex-start; gap: .5rem; min-inline-size: 0; }
.chat-row-own { justify-content: flex-end; }
.chat-message { min-inline-size: 0; max-inline-size: 90%; overflow-wrap: anywhere; }
.chat-row-own .chat-message { text-align: end; }
.chat-meta { display: flex; flex-wrap: wrap; gap: .15rem .5rem; align-items: baseline; font-size: .9rem; }
.chat-row-own .chat-meta { justify-content: flex-end; }
.chat-bubble { margin: .3rem 0 0; padding: .6rem .75rem; border-radius: .65rem; background: var(--surface-hover); white-space: pre-wrap; line-height: 1.55; text-align: start; }
.chat-row-own .chat-bubble { background: var(--primary-color); color: var(--primary-contrast-color, #fff); }
.chat-composer { padding: 1rem; }
.review-form { display: grid; gap: .6rem; }
.review-actions { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: .65rem; }
</style>
