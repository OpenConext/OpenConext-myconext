/**
 * Turns a value into inert text for use inside HTML: markup in it is shown literally.
 * Use this for plain-text values (names, translation keys, server data) that end up in
 * `dangerouslySetInnerHTML`. `sanitizeHtml` is for trusted HTML (our own translations).
 */
export const escapeHtml = (value: unknown): string =>
    String(value ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');

/** Escapes every string value of an interpolation object, leaving other values as they are. */
export const escapeHtmlValues = <T extends object>(values: T): T =>
    Object.fromEntries(
        Object.entries(values).map(([key, value]) => [
            key,
            typeof value === 'string' ? escapeHtml(value) : value,
        ]),
    ) as T;
