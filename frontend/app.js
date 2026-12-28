'use strict';

const postsContainer = document.getElementById('posts');
const dateFormatter = new Intl.DateTimeFormat('pl-PL', {
    dateStyle: 'medium',
    timeStyle: 'short'
});

function renderMessage(text, isError = false) {
    postsContainer.textContent = '';
    const el = document.createElement('p');
    el.textContent = text;
    if (isError) {
        el.className = 'error';
    }
    postsContainer.appendChild(el);
}

function createPostElement(post) {
    const article = document.createElement('article');
    article.className = 'post';

    const header = document.createElement('div');
    header.className = 'post-header';

    const topic = document.createElement('span');
    topic.className = 'topic';
    topic.textContent = post.topic ?? '';

    const author = document.createElement('span');
    author.className = 'author';
    author.textContent = post.author ?? '';

    header.append(topic, author);

    if (post.createdAt) {
        const parsed = new Date(post.createdAt);
        if (!Number.isNaN(parsed.getTime())) {
            const date = document.createElement('time');
            date.className = 'date';
            date.dateTime = post.createdAt;
            date.textContent = dateFormatter.format(parsed);
            header.appendChild(date);
        }
    }

    const title = document.createElement('h3');
    title.textContent = post.title ?? '';

    const content = document.createElement('p');
    content.textContent = post.content ?? '';

    article.append(header, title, content);
    return article;
}

async function loadPosts() {
    renderMessage('Ladowanie danych z serwera...');
    try {
        const response = await fetch('/api/v1/posts', {
            headers: { Accept: 'application/json' }
        });
        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        const data = await response.json();
        const items = Array.isArray(data) ? data : [];

        if (items.length === 0) {
            renderMessage('Brak postow w bazie danych.');
            return;
        }

        const fragment = document.createDocumentFragment();
        items.forEach((post) => fragment.appendChild(createPostElement(post)));
        postsContainer.textContent = '';
        postsContainer.appendChild(fragment);
    } catch (error) {
        renderMessage(`Blad polaczenia z API: ${error.message}`, true);
    }
}

loadPosts();