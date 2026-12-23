import fetch from '@system.fetch';

const API_URL = 'https://jsonplaceholder.typicode.com/todos/1';

export default {
    data: {
        statusText: 'Listo para probar',
        isLoading: false
    },
    testApi() {
        if (this.isLoading) {
            return;
        }

        this.isLoading = true;
        this.statusText = 'Consultando...';

        const self = this;
        fetch.fetch({
            url: API_URL,
            method: 'GET',
            responseType: 'text',
            success(response) {
                const httpCode = response && response.code !== undefined ? response.code : 'N/A';
                const title = self.extractTitle(response ? response.data : null);
                console.info('API spike success: code=' + httpCode + ', title=' + title);
                self.statusText = 'HTTP ' + httpCode + '\n' + title;
            },
            fail(data, code) {
                const errorCode = code !== undefined && code !== null ? code : 'desconocido';
                console.error('API spike failed: code=' + errorCode + ', data=' + data);
                self.statusText = 'Error: ' + errorCode;
            },
            complete() {
                self.isLoading = false;
            }
        });
    },
    extractTitle(rawData) {
        if (!rawData) {
            return '(sin datos)';
        }
        try {
            const parsed = typeof rawData === 'string' ? JSON.parse(rawData) : rawData;
            if (parsed && parsed.title) {
                return parsed.title;
            }
            return '(sin título)';
        } catch (e) {
            console.error('API spike JSON parse error');
            return 'Error al parsear JSON';
        }
    }
};
