// NovelBook NovelBook-compatible Open Runtime Shim (clean-room implementation)
(function (global) {
    "use strict";

    function __call(op, payload) {
        const raw = __nb_exec(String(op), JSON.stringify(payload == null ? {} : payload));
        const parsed = JSON.parse(raw);
        if (!parsed || parsed.ok !== true) {
            throw new Error((parsed && parsed.error) ? parsed.error : ("Bridge error: " + op));
        }
        return parsed.result;
    }

    const Response = {
        success: function (data, data2) {
            return JSON.stringify({
                code: 0,
                data: data === undefined ? null : data,
                data2: data2 === undefined ? null : data2,
            });
        },
        error: function (message) {
            return JSON.stringify({
                code: 1,
                data: message == null ? "Unknown extension error" : String(message),
            });
        },
    };

    function _Blob(base64, type) {
        const data = base64 ? String(base64) : "";
        const contentType = type ? String(type) : "";
        let padding = 0;
        if (data.endsWith("==")) padding = 2;
        else if (data.endsWith("=")) padding = 1;
        return {
            _isBlob: true,
            _base64: data,
            type: contentType,
            size: Math.max(0, Math.floor((data.length * 3) / 4) - padding),
            base64: function () { return data; },
            toString: function () { return data; },
        };
    }

    const Blob = {
        fromBase64: function (base64, type) {
            return _Blob(base64, type);
        },
    };

    function _EmptyHtmlElement() {
        return {
            _id: -1,
            select: function () { return _HtmlElements([]); },
            find: function () { return _HtmlElements([]); },
            selectFirst: function () { return _EmptyHtmlElement(); },
            attr: function (attribute, value) { return value !== undefined ? this : ""; },
            removeAttr: function () { return this; },
            absUrl: function () { return ""; },
            text: function () { return ""; },
            ownText: function () { return ""; },
            html: function () { return ""; },
            outerHtml: function () { return ""; },
            remove: function () { return this; },
            attributes: function () { return {}; },
            // Null (not another empty element) so `while (node != null)`
            // ancestor walks terminate, matching vBook semantics.
            parent: function () { return null; },
            children: function () { return _HtmlElements([]); },
            siblings: function () { return _HtmlElements([]); },
            val: function () { return ""; },
            hasClass: function () { return false; },
            tagName: function (newName) { return newName !== undefined ? this : ""; },
            indexOf: function () { return -1; },
            first: function () { return this; },
            last: function () { return this; },
            size: function () { return 0; },
            isEmpty: function () { return true; },
            toString: function () { return ""; },
            toJSON: function () { return ""; },
        };
    }

    function _HtmlElement(handleId) {
        if (handleId == null || handleId < 0) return _EmptyHtmlElement();
        return {
            _id: handleId,
            select: function (query) {
                const ids = __call("html.select", { id: handleId, query: String(query || "") });
                return _HtmlElements(ids);
            },
            find: function (query) {
                return this.select(query);
            },
            selectFirst: function (query) {
                return this.select(query).first();
            },
            attr: function (attribute, value) {
                if (value !== undefined) {
                    __call("html.setAttr", { id: handleId, name: String(attribute || ""), value: String(value) });
                    return this;
                }
                return __call("html.attr", { id: handleId, name: String(attribute || "") });
            },
            removeAttr: function (attribute) {
                __call("html.removeAttr", { id: handleId, name: String(attribute || "") });
                return this;
            },
            absUrl: function (attribute) {
                return __call("html.absUrl", { id: handleId, name: String(attribute || "") });
            },
            text: function () {
                return __call("html.text", { id: handleId });
            },
            ownText: function () {
                return __call("html.ownText", { id: handleId });
            },
            html: function () {
                return __call("html.html", { id: handleId });
            },
            outerHtml: function () {
                return __call("html.outerHtml", { id: handleId });
            },
            remove: function () {
                __call("html.remove", { id: handleId });
                return this;
            },
            attributes: function () {
                return __call("html.attributes", { id: handleId });
            },
            parent: function () {
                const parentId = __call("html.parent", { id: handleId });
                return parentId == null || parentId < 0 ? null : _HtmlElement(parentId);
            },
            children: function () {
                return _HtmlElements(__call("html.children", { id: handleId }));
            },
            siblings: function () {
                return _HtmlElements(__call("html.siblings", { id: handleId }));
            },
            val: function () {
                return __call("html.val", { id: handleId });
            },
            hasClass: function (name) {
                return __call("html.hasClass", { id: handleId, name: String(name || "") });
            },
            tagName: function (newName) {
                if (newName !== undefined) {
                    __call("html.tagName", { id: handleId, newName: String(newName) });
                    return this;
                }
                return __call("html.tagName", { id: handleId, newName: "" });
            },
            indexOf: function (substr) {
                return this.html().indexOf(substr);
            },
            first: function () { return this; },
            last: function () { return this; },
            size: function () { return 1; },
            isEmpty: function () { return false; },
            toString: function () {
                return this.html();
            },
            toJSON: function () {
                return this.html();
            },
        };
    }

    function _HtmlElements(handleIds) {
        const ids = Array.isArray(handleIds) ? handleIds : [];
        const obj = {
            _ids: ids,
            get length() { return ids.length; },
            size: function () { return ids.length; },
            isEmpty: function () { return ids.length === 0; },
            get: function (index) {
                if (index < 0 || index >= ids.length) return _EmptyHtmlElement();
                return _HtmlElement(ids[index]);
            },
            first: function () {
                return ids.length > 0 ? _HtmlElement(ids[0]) : _EmptyHtmlElement();
            },
            last: function () {
                return ids.length > 0 ? _HtmlElement(ids[ids.length - 1]) : _EmptyHtmlElement();
            },
            forEach: function (callback) {
                if (typeof callback !== "function") return;
                for (let i = 0; i < ids.length; i++) {
                    callback(_HtmlElement(ids[i]), i);
                }
            },
            map: function (callback) {
                const arr = [];
                if (typeof callback !== "function") return arr;
                for (let i = 0; i < ids.length; i++) {
                    arr.push(callback(_HtmlElement(ids[i]), i));
                }
                return arr;
            },
            filter: function (callback) {
                const kept = [];
                for (let i = 0; i < ids.length; i++) {
                    const el = _HtmlElement(ids[i]);
                    if (callback(el, i)) kept.push(ids[i]);
                }
                return _HtmlElements(kept);
            },
            select: function (query) {
                if (ids.length === 0) return _HtmlElements([]);
                const nextIds = __call("html.selectAll", { ids: ids, query: String(query || "") });
                return _HtmlElements(nextIds);
            },
            find: function (query) {
                return this.select(query);
            },
            eq: function (index) {
                if (index < 0 || index >= ids.length) return _HtmlElements([]);
                return _HtmlElements([ids[index]]);
            },
            selectFirst: function (query) {
                return this.select(query).first();
            },
            attr: function (attribute, value) {
                if (value !== undefined) {
                    if (ids.length > 0) __call("html.setAttrAll", { ids: ids, name: String(attribute || ""), value: String(value) });
                    return this;
                }
                return ids.length > 0 ? _HtmlElement(ids[0]).attr(attribute) : "";
            },
            removeAttr: function (attribute) {
                if (ids.length > 0) __call("html.removeAttrAll", { ids: ids, name: String(attribute || "") });
                return this;
            },
            tagName: function (newName) {
                if (newName !== undefined) {
                    if (ids.length > 0) __call("html.tagNameAll", { ids: ids, newName: String(newName) });
                    return this;
                }
                return ids.length > 0 ? _HtmlElement(ids[0]).tagName() : "";
            },
            text: function () {
                if (ids.length === 0) return "";
                return __call("html.textAll", { ids: ids });
            },
            html: function () {
                if (ids.length === 0) return "";
                return __call("html.htmlAll", { ids: ids });
            },
            outerHtml: function () {
                if (ids.length === 0) return "";
                return __call("html.outerHtmlAll", { ids: ids });
            },
            remove: function () {
                if (ids.length > 0) __call("html.removeAll", { ids: ids });
                return this;
            },
            attributes: function () {
                return ids.length > 0 ? _HtmlElement(ids[0]).attributes() : {};
            },
            each: function (callback) {
                this.forEach(callback);
                return this;
            },
            toString: function () {
                return this.html();
            },
            toJSON: function () {
                return this.html();
            },
        };
        obj[Symbol.iterator] = function () {
            let idx = 0;
            return {
                next: function () {
                    if (idx < ids.length) {
                        return { value: _HtmlElement(ids[idx++]), done: false };
                    }
                    return { done: true };
                },
            };
        };
        return obj;
    }

    const Html = {
        parse: function (text, baseUrl) {
            const id = __call("html.parse", {
                html: text == null ? "" : String(text),
                baseUrl: baseUrl ? String(baseUrl) : "",
            });
            return _HtmlElement(id);
        },
        clean: function (html, allowedTags) {
            return __call("html.clean", {
                html: html == null ? "" : String(html),
                tags: Array.isArray(allowedTags) ? allowedTags.map(String) : [],
            });
        },
    };

    function _normalizeBodyPayload(body) {
        if (body == null) return { bodyType: "none", body: null };
        if (body && body._isBlob) {
            return { bodyType: "blob", body: body._base64 || "", contentType: body.type || "" };
        }
        if (typeof body === "string") {
            return { bodyType: "string", body: body };
        }
        if (typeof body === "object") {
            return { bodyType: "json", body: JSON.stringify(body) };
        }
        return { bodyType: "string", body: String(body) };
    }

    function _caseInsensitiveHeaders(raw) {
        const map = raw || {};
        if (typeof Proxy !== "function") return map;
        return new Proxy(map, {
            get: function (target, prop, receiver) {
                if (typeof prop !== "string" || Object.prototype.hasOwnProperty.call(target, prop)) {
                    return Reflect.get(target, prop, receiver);
                }
                const lower = prop.toLowerCase();
                for (const k in target) {
                    if (Object.prototype.hasOwnProperty.call(target, k) && k.toLowerCase() === lower) {
                        return target[k];
                    }
                }
                return undefined;
            },
        });
    }

    function _HttpResponse(meta) {
        const id = meta.bodyId;
        const headersMap = meta.headers || {};
        const reqRaw = meta.request || { headers: {}, url: meta.url || "" };
        const reqHeadersMap = reqRaw.headers || {};
        const reqMeta = {
            headers: _caseInsensitiveHeaders(reqHeadersMap),
            url: reqRaw.url || meta.url || "",
            header: function (key) {
                const target = String(key || "").toLowerCase();
                for (const k in reqHeadersMap) {
                    if (Object.prototype.hasOwnProperty.call(reqHeadersMap, k) && k.toLowerCase() === target) {
                        return reqHeadersMap[k];
                    }
                }
                return "";
            },
        };
        return {
            request: reqMeta,
            headers: _caseInsensitiveHeaders(headersMap),
            header: function (key) {
                const target = String(key || "").toLowerCase();
                for (const k in headersMap) {
                    if (Object.prototype.hasOwnProperty.call(headersMap, k) && k.toLowerCase() === target) {
                        return headersMap[k];
                    }
                }
                return "";
            },
            status: meta.status,
            statusText: meta.statusText || "",
            ok: Boolean(meta.ok),
            url: meta.url || "",
            html: function (charset) {
                const rawHtml = this.text(charset);
                const docId = __call("html.parse", { html: rawHtml, baseUrl: this.url || "" });
                return _HtmlElement(docId);
            },
            text: function (charset) {
                return __call("http.decode", {
                    id: id,
                    mode: "text",
                    charset: charset ? String(charset) : "",
                });
            },
            string: function (charset) {
                return this.text(charset);
            },
            base64: function (charset) {
                return __call("http.decode", {
                    id: id,
                    mode: "base64",
                    charset: charset ? String(charset) : "",
                });
            },
            blob: function () {
                return _Blob(this.base64(), this.header("content-type") || "application/octet-stream");
            },
            json: function () {
                const body = this.text().replace(/^\uFEFF/, "").trim();
                try {
                    return JSON.parse(body);
                } catch (_) {
                    const status = this.status > 0 ? " (HTTP " + this.status + ")" : "";
                    if (!body) throw new Error("Nguồn trả phản hồi rỗng khi cần JSON" + status + ".");
                    if (body.startsWith("<")) throw new Error("Nguồn trả HTML thay vì JSON" + status + ".");
                    throw new Error("Phản hồi của nguồn không phải JSON hợp lệ" + status + ".");
                }
            },
            readLine: function () {
                return __call("http.readLine", { id: id });
            },
        };
    }

    function fetch(url, options) {
        const opts = options || {};
        const bodySpec = _normalizeBodyPayload(opts.body);
        const cleanHeaders = {};
        if (opts.headers && typeof opts.headers === "object") {
            for (const k in opts.headers) {
                if (Object.prototype.hasOwnProperty.call(opts.headers, k) && opts.headers[k] != null) {
                    cleanHeaders[k] = String(opts.headers[k]);
                }
            }
        }
        const defaultMethod = (opts.body != null || opts.params != null) ? "POST" : "GET";
        const meta = __call("http.request", {
            url: url == null ? "" : String(url),
            method: opts.method ? String(opts.method).toUpperCase() : defaultMethod,
            headers: cleanHeaders,
            queries: opts.queries || {},
            params: opts.params || null,
            bodyType: bodySpec.bodyType,
            body: bodySpec.body,
            contentType: bodySpec.contentType || null,
            timeout: Number(opts.timeout) || 0,
        });
        return _HttpResponse(meta);
    }

    function _createHttpBuilder(url, method) {
        const opts = { method: method, headers: {}, queries: {} };
        return {
            headers: function (data) {
                if (data && typeof data === "object") {
                    for (const k in data) {
                        if (Object.prototype.hasOwnProperty.call(data, k) && data[k] != null) {
                            opts.headers[k] = String(data[k]);
                        }
                    }
                }
                return this;
            },
            params: function (data) {
                if (method === "GET") opts.queries = data || {};
                else opts.params = data || {};
                return this;
            },
            queries: function (data) {
                opts.queries = data || {};
                return this;
            },
            body: function (data) {
                opts.body = data;
                return this;
            },
            binary: function (data, type) {
                opts.body = Blob.fromBase64(data, type);
                return this;
            },
            timeout: function (ms) {
                opts.timeout = Number(ms) || 0;
                return this;
            },
            string: function (charset) {
                return fetch(url, opts).text(charset);
            },
            text: function (charset) {
                return fetch(url, opts).text(charset);
            },
            json: function () {
                return fetch(url, opts).json();
            },
            blob: function () {
                return fetch(url, opts).blob();
            },
            html: function (charset) {
                return fetch(url, opts).html(charset);
            },
            response: function () {
                return fetch(url, opts);
            },
            url: function () {
                return fetch(url, opts).url;
            },
        };
    }

    const Http = {
        get: function (url) { return _createHttpBuilder(String(url || ""), "GET"); },
        post: function (url) { return _createHttpBuilder(String(url || ""), "POST"); },
        request: function (method, url) {
            return _createHttpBuilder(String(url || ""), String(method || "GET").toUpperCase());
        },
    };

    const UserAgent = {
        system: function () { return __call("ua.get", { kind: "system" }); },
        chrome: function () { return __call("ua.get", { kind: "chrome" }); },
        android: function () { return __call("ua.get", { kind: "android" }); },
        ios: function () { return __call("ua.get", { kind: "ios" }); },
    };

    const Log = {
        log: function () {
            const msg = Array.prototype.slice.call(arguments).map(function (a) {
                return typeof a === "object" ? JSON.stringify(a) : String(a);
            }).join(" ");
            __call("log.write", { message: msg });
        },
        info: function () { Log.log.apply(Log, arguments); },
        warn: function () { Log.log.apply(Log, arguments); },
        error: function () { Log.log.apply(Log, arguments); },
        debug: function () { Log.log.apply(Log, arguments); },
    };
    const Console = Log;

    function _Browser(browserId) {
        return {
            launch: function (url, timeout) {
                const html = __call("browser.launch", {
                    id: browserId,
                    url: String(url || ""),
                    timeout: typeof timeout === "number" ? timeout : 15000,
                });
                return Html.parse(html, String(url || ""));
            },
            launchAsync: function (url) {
                __call("browser.launchAsync", { id: browserId, url: String(url || "") });
            },
            loadHtml: function (baseUrl, html) {
                __call("browser.loadHtml", {
                    id: browserId,
                    baseUrl: String(baseUrl || ""),
                    html: String(html || ""),
                });
            },
            getVariable: function (name) {
                return __call("browser.getVariable", { id: browserId, name: String(name || "") });
            },
            callJs: function (script, timeout) {
                const waitMs = (typeof timeout === "number" && !isNaN(timeout)) ? timeout : (Number(timeout) || 350);
                const html = __call("browser.callJs", {
                    id: browserId,
                    script: String(script || ""),
                    timeout: waitMs,
                });
                return Html.parse(html);
            },
            block: function (urls) {
                __call("browser.block", {
                    id: browserId,
                    patterns: Array.isArray(urls) ? urls.map(String) : [String(urls || "")],
                });
            },
            urls: function () {
                return __call("browser.urls", { id: browserId });
            },
            waitUrl: function (urls, timeout) {
                const patterns = Array.isArray(urls) ? urls.map(String) : [String(urls || "")];
                return __call("browser.waitUrl", {
                    id: browserId,
                    patterns: patterns,
                    timeout: typeof timeout === "number" ? timeout : 12000,
                });
            },
            setUserAgent: function (ua) {
                __call("browser.setUserAgent", { id: browserId, userAgent: String(ua || "") });
            },
            html: function (timeout) {
                const raw = __call("browser.html", {
                    id: browserId,
                    timeout: typeof timeout === "number" ? timeout : 12000,
                });
                return Html.parse(raw);
            },
            close: function () {
                __call("browser.close", { id: browserId });
            },
        };
    }

    const Engine = {
        newBrowser: function () {
            const id = __call("browser.create", {});
            const browser = _Browser(id);
            browser.setUserAgent(UserAgent.system());
            return browser;
        },
    };

    const Script = {
        execute: function (script, name, input) {
            const args = Array.prototype.slice.call(arguments, 1);
            return __call("script.execute", {
                script: String(script || ""),
                args: args,
            });
        },
    };

    const localStorage = {
        getItem: function (k) { return __call("storage.get", { ns: "local", key: String(k) }); },
        setItem: function (k, v) { __call("storage.set", { ns: "local", key: String(k), value: v == null ? null : String(v) }); },
        removeItem: function (k) { __call("storage.remove", { ns: "local", key: String(k) }); },
        clear: function () { __call("storage.clear", { ns: "local" }); },
    };

    const cacheStorage = {
        getItem: function (k) { return __call("storage.get", { ns: "cache", key: String(k) }); },
        setItem: function (k, v) { __call("storage.set", { ns: "cache", key: String(k), value: v == null ? null : String(v) }); },
        removeItem: function (k) { __call("storage.remove", { ns: "cache", key: String(k) }); },
        clear: function () { __call("storage.clear", { ns: "cache" }); },
    };

    const localConfig = {
        getItem: function (key, defaultValue) {
            const v = __call("storage.get", { ns: "config", key: String(key) });
            return (v == null && defaultValue !== undefined) ? defaultValue : v;
        },
        setItem: function (key, value) {
            __call("storage.set", { ns: "config", key: String(key), value: value == null ? null : String(value) });
        },
        get: function (k) { return this.getItem(k); },
        set: function (k, v) { this.setItem(k, v); },
    };

    const localCookie = {
        getCookie: function (url) {
            return __call("cookie.get", { url: url ? String(url) : "" });
        },
        setCookie: function (urlOrCookie, maybeCookie) {
            if (maybeCookie === undefined) {
                return __call("cookie.set", { url: "", cookie: urlOrCookie == null ? "" : String(urlOrCookie) });
            }
            return __call("cookie.set", {
                url: urlOrCookie ? String(urlOrCookie) : "",
                cookie: maybeCookie == null ? "" : String(maybeCookie),
            });
        },
    };

    const localDatabase = {
        list: function (bookId, table, offset, limit) {
            return __call("db.list", {
                bookId: String(bookId || ""),
                table: String(table || ""),
                offset: offset == null ? 0 : Number(offset),
                limit: limit == null ? -1 : Number(limit),
            });
        },
        search: function (bookId, table, query, offset, limit) {
            return __call("db.search", {
                bookId: String(bookId || ""),
                table: String(table || ""),
                query: query == null ? "" : String(query),
                offset: offset == null ? 0 : Number(offset),
                limit: limit == null ? -1 : Number(limit),
            });
        },
        get: function (bookId, table, key) {
            return __call("db.get", {
                bookId: String(bookId || ""),
                table: String(table || ""),
                key: String(key || ""),
            });
        },
        count: function (bookId, table, query) {
            return __call("db.count", {
                bookId: String(bookId || ""),
                table: String(table || ""),
                query: query == null ? "" : String(query),
            });
        },
        upsert: function (bookId, table, key, value) {
            return __call("db.upsert", {
                bookId: String(bookId || ""),
                table: String(table || ""),
                key: String(key || ""),
                value: value == null ? "" : String(value),
            });
        },
        upsertAll: function (bookId, table, items) {
            return __call("db.upsertAll", {
                bookId: String(bookId || ""),
                table: String(table || ""),
                items: items && typeof items === "object" ? items : {},
            });
        },
        delete: function (bookId, table, key) {
            return __call("db.delete", {
                bookId: String(bookId || ""),
                table: String(table || ""),
                key: String(key || ""),
            });
        },
        clear: function (bookId, table) {
            return __call("db.clear", {
                bookId: String(bookId || ""),
                table: String(table || ""),
            });
        },
    };

    function _wordArray(b64) {
        return {
            _b64: b64 || "",
            clone: function () { return _wordArray(this._b64); },
            toString: function (encoder) {
                if (encoder && typeof encoder.stringify === "function") {
                    return encoder.stringify(this);
                }
                return __call("crypto.encode", { dataB64: this._b64, encoding: "hex" });
            },
        };
    }

    function _toB64(input) {
        if (input && typeof input._b64 === "string") return input._b64;
        return __call("crypto.toBase64", { text: String(input == null ? "" : input) });
    }

    function _cipherImpl(algName) {
        return {
            encrypt: function (message, key, cfg) {
                const options = cfg || {};
                const res = __call("crypto.cipher", {
                    alg: algName,
                    encrypt: true,
                    dataB64: _toB64(message),
                    keyB64: key && key._b64 ? key._b64 : "",
                    keyText: (!key || key._b64) ? null : String(key),
                    ivB64: options.iv ? _toB64(options.iv) : "",
                    mode: options.mode ? String(options.mode) : "CBC",
                    padding: options.padding ? String(options.padding) : "PKCS5Padding",
                });
                const cipherWa = _wordArray(res.dataB64 || "");
                const saltWa = res.saltB64 ? _wordArray(res.saltB64) : undefined;
                const openSslB64 = res.openSslB64 || res.dataB64 || "";
                return {
                    ciphertext: cipherWa,
                    salt: saltWa,
                    toString: function (fmt) {
                        if (fmt && typeof fmt.stringify === "function") return fmt.stringify(this);
                        return openSslB64;
                    },
                };
            },
            decrypt: function (cipherParams, key, cfg) {
                const options = cfg || {};
                let cipherB64;
                if (typeof cipherParams === "string") {
                    cipherB64 = cipherParams;
                } else if (cipherParams && cipherParams.ciphertext) {
                    cipherB64 = _toB64(cipherParams.ciphertext);
                } else {
                    cipherB64 = _toB64(cipherParams);
                }
                const res = __call("crypto.cipher", {
                    alg: algName,
                    encrypt: false,
                    dataB64: cipherB64,
                    keyB64: key && key._b64 ? key._b64 : "",
                    keyText: (!key || key._b64) ? null : String(key),
                    ivB64: options.iv ? _toB64(options.iv) : "",
                    mode: options.mode ? String(options.mode) : "CBC",
                    padding: options.padding ? String(options.padding) : "PKCS5Padding",
                });
                return _wordArray(res.dataB64 || "");
            },
        };
    }

    const CryptoJS = {
        lib: {
            WordArray: {
                create: function (val) {
                    if (val && typeof val._b64 === "string") return _wordArray(val._b64);
                    if (typeof val === "string") return _wordArray(_toB64(val));
                    return _wordArray("");
                },
                random: function (nBytes) {
                    return _wordArray(__call("crypto.randomBytes", { length: Number(nBytes) || 16 }));
                },
            },
            CipherParams: {
                create: function (cfg) {
                    const out = {};
                    if (cfg && typeof cfg === "object") {
                        for (const k in cfg) {
                            if (Object.prototype.hasOwnProperty.call(cfg, k)) out[k] = cfg[k];
                        }
                    }
                    out.toString = function (fmt) {
                        if (fmt && typeof fmt.stringify === "function") return fmt.stringify(out);
                        return out.ciphertext ? CryptoJS.enc.Base64.stringify(out.ciphertext) : "";
                    };
                    return out;
                },
            },
        },
        format: {
            OpenSSL: {
                stringify: function (cipherParams) {
                    if (cipherParams && cipherParams.salt) {
                        const prefix = __call("crypto.fromEncoding", { text: "Salted__", encoding: "utf8" });
                        const pWa = _wordArray(prefix);
                        const combinedHex = CryptoJS.enc.Hex.stringify(pWa) +
                            CryptoJS.enc.Hex.stringify(cipherParams.salt) +
                            CryptoJS.enc.Hex.stringify(cipherParams.ciphertext);
                        return CryptoJS.enc.Base64.stringify(CryptoJS.enc.Hex.parse(combinedHex));
                    }
                    return cipherParams && cipherParams.ciphertext
                        ? CryptoJS.enc.Base64.stringify(cipherParams.ciphertext)
                        : "";
                },
                parse: function (openSslStr) {
                    return CryptoJS.lib.CipherParams.create({
                        ciphertext: CryptoJS.enc.Base64.parse(String(openSslStr || "")),
                    });
                },
            },
        },
        enc: {
            Base64: {
                parse: function (b64) { return _wordArray(String(b64 || "")); },
                stringify: function (wa) { return wa && wa._b64 ? wa._b64 : _toB64(wa); },
            },
            Base64url: {
                parse: function (b64u) { return _wordArray(__call("crypto.fromEncoding", { text: String(b64u || ""), encoding: "base64url" })); },
                stringify: function (wa) { return __call("crypto.encode", { dataB64: _toB64(wa), encoding: "base64url" }); },
            },
            Utf8: {
                parse: function (str) { return _wordArray(__call("crypto.fromEncoding", { text: String(str || ""), encoding: "utf8" })); },
                stringify: function (wa) { return __call("crypto.encode", { dataB64: _toB64(wa), encoding: "utf8" }); },
            },
            Hex: {
                parse: function (hex) { return _wordArray(__call("crypto.fromEncoding", { text: String(hex || ""), encoding: "hex" })); },
                stringify: function (wa) { return __call("crypto.encode", { dataB64: _toB64(wa), encoding: "hex" }); },
            },
            Latin1: {
                parse: function (str) { return _wordArray(__call("crypto.fromEncoding", { text: String(str || ""), encoding: "latin1" })); },
                stringify: function (wa) { return __call("crypto.encode", { dataB64: _toB64(wa), encoding: "latin1" }); },
            },
        },
        mode: {
            CBC: { toString: function () { return "CBC"; } },
            ECB: { toString: function () { return "ECB"; } },
            CFB: { toString: function () { return "CFB"; } },
            OFB: { toString: function () { return "OFB"; } },
            CTR: { toString: function () { return "CTR"; } },
        },
        pad: {
            Pkcs7: { toString: function () { return "PKCS5Padding"; } },
            NoPadding: { toString: function () { return "NoPadding"; } },
            ZeroPadding: { toString: function () { return "ZeroPadding"; } },
        },
        MD5: function (msg) {
            return _wordArray(__call("crypto.digest", { alg: "MD5", dataB64: _toB64(msg) }));
        },
        SHA1: function (msg) {
            return _wordArray(__call("crypto.digest", { alg: "SHA-1", dataB64: _toB64(msg) }));
        },
        SHA224: function (msg) {
            return _wordArray(__call("crypto.digest", { alg: "SHA-224", dataB64: _toB64(msg) }));
        },
        SHA256: function (msg) {
            return _wordArray(__call("crypto.digest", { alg: "SHA-256", dataB64: _toB64(msg) }));
        },
        SHA384: function (msg) {
            return _wordArray(__call("crypto.digest", { alg: "SHA-384", dataB64: _toB64(msg) }));
        },
        SHA512: function (msg) {
            return _wordArray(__call("crypto.digest", { alg: "SHA-512", dataB64: _toB64(msg) }));
        },
        HmacMD5: function (msg, key) {
            return _wordArray(__call("crypto.hmac", { alg: "HmacMD5", dataB64: _toB64(msg), keyB64: _toB64(key) }));
        },
        HmacSHA1: function (msg, key) {
            return _wordArray(__call("crypto.hmac", { alg: "HmacSHA1", dataB64: _toB64(msg), keyB64: _toB64(key) }));
        },
        HmacSHA224: function (msg, key) {
            return _wordArray(__call("crypto.hmac", { alg: "HmacSHA224", dataB64: _toB64(msg), keyB64: _toB64(key) }));
        },
        HmacSHA256: function (msg, key) {
            return _wordArray(__call("crypto.hmac", { alg: "HmacSHA256", dataB64: _toB64(msg), keyB64: _toB64(key) }));
        },
        HmacSHA384: function (msg, key) {
            return _wordArray(__call("crypto.hmac", { alg: "HmacSHA384", dataB64: _toB64(msg), keyB64: _toB64(key) }));
        },
        HmacSHA512: function (msg, key) {
            return _wordArray(__call("crypto.hmac", { alg: "HmacSHA512", dataB64: _toB64(msg), keyB64: _toB64(key) }));
        },
        PBKDF2: function (password, salt, cfg) {
            const options = cfg || {};
            const keySizeWords = options.keySize || 4;
            return _wordArray(__call("crypto.kdf", {
                kind: "pbkdf2",
                passwordB64: _toB64(password),
                saltB64: _toB64(salt),
                keyBytes: Number(keySizeWords) * 4,
                iterations: Number(options.iterations) || 1000,
                hasher: options.hasher ? String(options.hasher._name || "SHA1") : "SHA1",
            }));
        },
        EvpKDF: function (password, salt, cfg) {
            const options = cfg || {};
            const keySizeWords = options.keySize || 4;
            return _wordArray(__call("crypto.kdf", {
                kind: "evpkdf",
                passwordB64: _toB64(password),
                saltB64: _toB64(salt),
                keyBytes: Number(keySizeWords) * 4,
                iterations: Number(options.iterations) || 1,
                hasher: options.hasher ? String(options.hasher._name || "MD5") : "MD5",
            }));
        },
        algo: {
            MD5: { _name: "MD5" },
            SHA1: { _name: "SHA1" },
            SHA256: { _name: "SHA256" },
            SHA512: { _name: "SHA512" },
        },
        AES: _cipherImpl("AES"),
        DES: _cipherImpl("DES"),
        TripleDES: _cipherImpl("TripleDES"),
        RC4: _cipherImpl("RC4"),
        RC4Drop: _cipherImpl("RC4"),
    };

    const __loadedPaths = Object.create(null);
    function load(path) {
        const key = String(path || "").trim();
        if (!key || __loadedPaths[key]) return;
        __loadedPaths[key] = true;
        const code = __nb_load(key);
        if (code) {
            // Convert top-level let/const declarations only in dynamic load() fallback
            // so dynamically loaded helpers remain visible on globalThis.
            const normalized = code.replace(/(^|\n)[ \t]*(?:let|const)[ \t]+/g, "$1var ");
            (0, eval)(normalized);
        }
    }

    // NovelBook-compatible synchronous WebSocket: new WebSocket(url, headers).connect(); socket.message().
    function WebSocket(url, headers) {
        const hdrs = headers && typeof headers === "object" ? headers : {};
        const wsId = __call("ws.create", { url: String(url || ""), headers: hdrs });
        function frameOf(r) {
            return { type: r && r.type != null ? String(r.type) : "close", data: r && r.data != null ? String(r.data) : "" };
        }
        const socket = {
            CONNECTING: 0,
            OPEN: 1,
            CLOSING: 2,
            CLOSED: 3,
            url: String(url || ""),
            headers: hdrs,
            get readyState() { return Number(__call("ws.state", { id: wsId })); },
            connect: function () { __call("ws.connect", { id: wsId }); return socket; },
            message: function (timeoutMs) {
                const payload = { id: wsId };
                if (typeof timeoutMs === "number") payload.timeout = timeoutMs;
                return frameOf(__call("ws.message", payload));
            },
            receive: function (timeoutMs) { return socket.message(timeoutMs); },
            send: function (data) {
                if (typeof data === "string") return socket.sendText(data);
                return socket.sendBuffer(data);
            },
            sendText: function (message) {
                return __call("ws.sendText", { id: wsId, data: message == null ? "" : String(message) });
            },
            sendBuffer: function (data) {
                const b64 = data && data._isBlob ? data.base64() : String(data == null ? "" : data);
                return __call("ws.sendBuffer", { id: wsId, data: b64 });
            },
            close: function () { return __call("ws.close", { id: wsId }); },
        };
        return socket;
    }

    function _Canvas(canvasId) {
        return {
            drawImage: function () {
                if (arguments.length < 3 || !arguments[0]) return;
                const imgId = arguments[0].image;
                const coords = Array.prototype.slice.call(arguments, 1).map(Number);
                __call("graphics.drawImage", { canvasId: canvasId, imageId: imgId, args: coords });
            },
            capture: function () {
                return __call("graphics.capture", { canvasId: canvasId });
            },
        };
    }

    const Graphics = {
        createCanvas: function (width, height) {
            const id = __call("graphics.createCanvas", { width: Number(width) || 1, height: Number(height) || 1 });
            return _Canvas(id);
        },
        createImage: function (base64) {
            const info = __call("graphics.createImage", { base64: base64 == null ? "" : String(base64) });
            return { image: info.id, width: info.width, height: info.height };
        },
        captureImage: function (image) {
            const imageId = image && typeof image === "object" ? image.image : image;
            return __call("graphics.captureImage", { imageId: Number(imageId) || -1 });
        },
    };

    const Qt = {
        translate: function (text) { return text == null ? null : String(text); },
    };

    const localBook = {
        getInfo: function () { return null; },
        getTableOfContent: function () { return []; },
        getChapterContent: function () { return null; },
        getNames: function () { return {}; },
        addName: function () { return false; },
        getQtNames: function () { return {}; },
        addQtName: function () { return false; },
        getQtVietPhrases: function () { return {}; },
        addQtVietPhrase: function () { return false; },
    };

    const ai = {
        getToolList: function () { return []; },
        executeTool: function () { return {}; },
        emitToken: function () { return true; },
        emitStatus: function () { return true; },
    };

    function sleep(ms) {
        __nb_sleep(Number(ms) || 0);
    }

    global.Response = Response;
    global.Blob = Blob;
    global.Html = Html;
    global.fetch = fetch;
    global.Http = Http;
    global.UserAgent = UserAgent;
    global.Log = Log;
    global.Console = Console;
    global.console = Console;
    global.Engine = Engine;
    global.Script = Script;
    global.localStorage = localStorage;
    global.cacheStorage = cacheStorage;
    global.localConfig = localConfig;
    global.localCookie = localCookie;
    global.localDatabase = localDatabase;
    if (!global.crypto || typeof global.crypto.getRandomValues !== "function") {
        const _b64Chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        function _decodeB64Bytes(b64) {
            const clean = String(b64 || "").replace(/[^A-Za-z0-9+/=]/g, "");
            const out = [];
            for (let i = 0; i < clean.length; i += 4) {
                const e1 = _b64Chars.indexOf(clean[i]);
                const e2 = _b64Chars.indexOf(clean[i + 1]);
                const e3 = clean[i + 2] === "=" ? -1 : _b64Chars.indexOf(clean[i + 2]);
                const e4 = clean[i + 3] === "=" ? -1 : _b64Chars.indexOf(clean[i + 3]);
                if (e1 < 0 || e2 < 0) break;
                out.push((e1 << 2) | (e2 >> 4));
                if (e3 >= 0) out.push(((e2 & 15) << 4) | (e3 >> 2));
                if (e4 >= 0) out.push(((e3 & 3) << 6) | e4);
            }
            return out;
        }
        global.crypto = {
            getRandomValues: function (typedArray) {
                if (!typedArray || typeof typedArray.byteLength !== "number") {
                    throw new TypeError("Expected TypedArray");
                }
                const totalBytes = typedArray.byteLength;
                const view = new Uint8Array(typedArray.buffer, typedArray.byteOffset, totalBytes);
                let offset = 0;
                while (offset < totalBytes) {
                    const chunk = Math.min(256, totalBytes - offset);
                    const bytes = _decodeB64Bytes(__call("crypto.randomBytes", { length: chunk }));
                    for (let i = 0; i < chunk && i < bytes.length; i++) {
                        view[offset + i] = bytes[i];
                    }
                    offset += chunk;
                }
                return typedArray;
            },
        };
    }

    if (!global.CryptoJS) global.CryptoJS = CryptoJS;
    global.Graphics = Graphics;
    global.Qt = Qt;
    global.localBook = localBook;
    global.ai = ai;
    global.load = load;
    global.sleep = sleep;
    global.WebSocket = WebSocket;
})(globalThis);
