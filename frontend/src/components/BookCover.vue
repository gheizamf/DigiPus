<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import type { Book } from '@/data/books';
import { bookCoverUrl } from '@/service/digipusApi';

const props = withDefaults(defineProps<{
    book: Pick<Book, 'id' | 'hasCover' | 'coverRevision'>;
    size?: 'card' | 'detail';
}>(), { size: 'card' });

const source = computed(() => props.book.hasCover
    ? bookCoverUrl(props.book.id) + (props.book.coverRevision ? '?v=' + encodeURIComponent(props.book.coverRevision) : '')
    : '');
const failed = ref(false);
watch(source, () => { failed.value = false; });
</script>

<template>
    <div class="book-cover" :class="'book-cover--' + size" aria-hidden="true">
        <img v-if="source && !failed" :key="source" :src="source" alt=""
            :loading="size === 'detail' ? 'eager' : 'lazy'" @error="failed = true" />
        <i v-else class="pi pi-book"></i>
    </div>
</template>

<style scoped>
.book-cover {
    display: grid;
    place-items: center;
    overflow: hidden;
    background: var(--surface-hover);
    color: var(--primary-color);
    border-radius: .5rem;
}
.book-cover img { display: block; width: 100%; height: 100%; object-fit: contain; }
.book-cover--card { height: 10rem; font-size: 1.4rem; }
.book-cover--detail {
    width: 100%;
    max-width: 17rem;
    aspect-ratio: 4 / 5;
    font-size: clamp(2rem, 6vw, 4rem);
}
@media (max-width: 47.99rem) {
    .book-cover--detail { width: min(100%, 12rem); }
}
</style>
