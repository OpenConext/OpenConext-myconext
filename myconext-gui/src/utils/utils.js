import {logout} from "../api/index.js";

export function isEmpty(obj) {
    if (obj === undefined || obj === null) {
        return true;
    }
    if (Array.isArray(obj)) {
        return obj.length === 0;
    }
    if (typeof obj === "string") {
        return obj.trim().length === 0;
    }
    if (typeof obj === "object") {
        return Object.keys(obj).length === 0;
    }
    return false;
}

export const splitListSemantically = (arr, lastSeparator) => {
    return [arr.slice(0, -1).join(", "), arr.slice(-1)[0]].join(arr.length < 2 ? "" : ` ${lastSeparator} `);
}

export const stopEvent = e => {
    if (e !== undefined && e !== null) {
        e.preventDefault();
        e.stopPropagation();
        return false;
    }
    return true;
}

export const doLogOutAfterRateLimit = accountBaseUrl => {
    logout().then(() => {
        window.location.href = `${accountBaseUrl}/doLogout?param=${encodeURIComponent("ratelimit=true")}`;
    });
}

export const redirectToLogin = (loginUrl, redirectTo) => {
    const url = new URL(loginUrl);
    url.searchParams.set("redirect_path", redirectTo || "/");
    url.searchParams.set("registration_id", "my_conext");
    window.location.href = url.toString();
}

export const hasSecondFactor = user => (user.loginOptions || []).includes("useApp");


export const escapeHtml = value => String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
