<script setup lang="ts">
import { RouterLink } from 'vue-router';
import Tag from 'primevue/tag';
import BookCover from '@/components/BookCover.vue';
import type { Book } from '@/data/books';

defineProps<{ book: Readonly<Book> }>();
</script>

<template>
    <article class="collection-book">
        <BookCover :book="book" />
        <div class="collection-book-content">
            <Tag :value="book.category" severity="secondary" />
            <h3>
                <RouterLink :to="{ name: 'book-detail', params: { id: book.id } }">
                    {{ book.title }}
                </RouterLink>
            </h3>
            <p class="collection-muted">{{ book.author }}</p>
        </div>
    </article>
</template>

<style scoped>
.collection-book { display: grid; gap: .875rem; height: 100%; padding: 1rem; border: 1px solid var(--surface-border); border-radius: var(--content-border-radius, .75rem); background: var(--surface-card); }
.collection-book-content { min-width: 0; }
.collection-book h3 { margin: .55rem 0 .25rem; font-size: 1.1rem; font-weight: 650; overflow-wrap: anywhere; }
.collection-book h3 a { text-decoration: underline; text-underline-offset: .2em; }
.collection-muted { margin: 0; color: var(--text-color-secondary); overflow-wrap: anywhere; }
</style>
