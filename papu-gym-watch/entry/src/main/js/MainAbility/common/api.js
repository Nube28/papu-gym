import fetch from '@system.fetch';
import config from './config.js';

function normalizeBaseUrl(url) {
    if (!url || typeof url !== 'string') {
        return '';
    }
    var trimmed = url.trim();
    while (trimmed.length > 0 && trimmed.charAt(trimmed.length - 1) === '/') {
        trimmed = trimmed.substring(0, trimmed.length - 1);
    }
    return trimmed;
}

function parseJsonSafe(rawData) {
    if (!rawData) {
        return null;
    }
    if (typeof rawData === 'object') {
        return rawData;
    }
    try {
        return JSON.parse(rawData);
    } catch (e) {
        return null;
    }
}

function buildErrorMessage(httpCode, parsedBody) {
    if (parsedBody && parsedBody.detail) {
        return 'HTTP ' + httpCode + ': ' + parsedBody.detail;
    }
    if (parsedBody && parsedBody.title) {
        return 'HTTP ' + httpCode + ': ' + parsedBody.title;
    }
    return 'HTTP ' + httpCode;
}

function requestJson(method, path, bodyObj, onSuccess, onError, onComplete) {
    var baseUrl = normalizeBaseUrl(config.API_BASE_URL);
    if (!baseUrl || baseUrl.indexOf('https://') !== 0) {
        if (onError) {
            onError('Configura API_BASE_URL con HTTPS en config.js');
        }
        if (onComplete) {
            onComplete();
        }
        return;
    }

    var headers = {
        'X-API-Key': config.API_KEY || ''
    };

    var finished = false;
    function finishOnce() {
        if (!finished) {
            finished = true;
            if (onComplete) {
                onComplete();
            }
        }
    }

    var options = {
        url: baseUrl + path,
        method: method,
        header: headers,
        responseType: 'text',
        success: function (response) {
            var code = response && response.code !== undefined ? response.code : 0;
            var parsed = parseJsonSafe(response ? response.data : null);

            if (code >= 200 && code < 300) {
                if (parsed !== null) {
                    if (onSuccess) {
                        onSuccess(parsed, code);
                    }
                } else if (onError) {
                    onError('Respuesta JSON vacia o invalida');
                }
            } else if (onError) {
                onError(buildErrorMessage(code, parsed));
            }
            finishOnce();
        },
        fail: function (data, code) {
            var numericCode = Number(code);
            if (!isNaN(numericCode) && numericCode >= 200 && numericCode < 300) {
                var parsedOk = parseJsonSafe(data);
                if (onSuccess) {
                    onSuccess(parsedOk || { ok: true }, numericCode);
                }
                finishOnce();
                return;
            }
            var errCode = code !== undefined && code !== null ? code : 'red';
            console.error('Watch API fail: method=' + method + ', path=' + path + ', code=' + errCode + ', data=' + data);
            if (onError) {
                onError('Error red (' + errCode + ')');
            }
            finishOnce();
        },
        complete: function () {
            finishOnce();
        }
    };

    if (bodyObj !== null && bodyObj !== undefined) {
        headers['Content-Type'] = 'application/json';
        options.data = JSON.stringify(bodyObj);
    }

    fetch.fetch(options);
}

export function fetchWatchPlan(onSuccess, onError, onComplete) {
    requestJson('GET', '/api/v1/watch/plan', null, onSuccess, onError, onComplete);
}

export function fetchWatchDay(dayId, onSuccess, onError, onComplete) {
    requestJson('GET', '/api/v1/watch/day/' + dayId, null, onSuccess, onError, onComplete);
}

export function postWatchSet(payload, onSuccess, onError, onComplete) {
    requestJson('POST', '/api/v1/watch/sets', payload, onSuccess, onError, onComplete);
}

export function finishWatchSession(sessionId, onSuccess, onError, onComplete) {
    requestJson('POST', '/api/v1/watch/sessions/' + sessionId + '/finish', {}, onSuccess, onError, onComplete);
}
