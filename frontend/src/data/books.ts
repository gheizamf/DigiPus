import { readonly } from 'vue';
import { arrayOf, isObject, isPositiveId, tabRef } from '@/data/demoTabStorage';

export interface Book {
    id: string;
    title: string;
    author: string;
    category: string;
    isbn?: string;
    synopsis: string;
    available: boolean;
    copies: number;
    hasCover?: boolean;
    coverRevision?: string | null;
    pdfPages?: number | null;
}

export type BookInput = Omit<Book, 'id' | 'hasCover' | 'coverRevision' | 'pdfPages'>;

const initialBooks: Book[] = [
    {
        id: 'merawat-bumi',
        title: 'Merawat Bumi',
        author: 'Alya Pratama',
        category: 'Lingkungan',
        synopsis: 'Panduan sehari-hari untuk mengurangi sampah dan menjaga lingkungan.',
        copies: 3,
        available: true
    },
    {
        id: 'dasar-pemrograman',
        title: 'Dasar Pemrograman',
        author: 'Bima Santoso',
        category: 'Teknologi',
        synopsis: 'Pengenalan variabel, kondisi, dan perulangan untuk pemula.',
        copies: 3,
        available: true
    },
    {
        id: 'cerita-dari-pesisir',
        title: 'Cerita dari Pesisir',
        author: 'Nadia Putri',
        category: 'Fiksi',
        synopsis: 'Kisah persahabatan tiga anak yang tumbuh di desa nelayan.',
        copies: 3,
        available: false
    }
];

function isBook(value: unknown): value is Book {
    return isObject(value) && typeof value.id === 'string' &&
        typeof value.title === 'string' && typeof value.author === 'string' &&
        typeof value.category === 'string' && typeof value.synopsis === 'string' &&
        (value.isbn === undefined || typeof value.isbn === 'string') &&
        typeof value.available === 'boolean' && isPositiveId(value.copies) && value.copies <= 999;
}

const collection = tabRef('digipus:demo-books:v1', initialBooks, arrayOf(isBook));
const nextBookId = tabRef('digipus:demo-next-book-id:v1', 1, isPositiveId);

export const books = readonly(collection.value);

export function addBook(input: BookInput): Book {
    let id: string;
    do {
        id = 'ebook-' + nextBookId.value++;
    } while (collection.value.some((item) => item.id === id));

    const book: Book = {
        ...input,
        id
    };

    collection.value.push(book);
    return book;
}

export function updateBook(id: string, input: BookInput): boolean {
    const book = collection.value.find((item) => item.id === id);

    if (!book) {
        return false;
    }

    Object.assign(book, input);
    return true;
}

export function removeBook(id: string): boolean {
    const index = collection.value.findIndex((book) => book.id === id);

    if (index === -1) {
        return false;
    }

    collection.value.splice(index, 1);
    return true;
}


export function rememberCatalogBook(book: Book) {
    const cached = collection.value.find((item) => item.id === book.id);

    if (cached) {
        Object.assign(cached, book);
    } else {
        collection.value.push({ ...book });
    }
}
