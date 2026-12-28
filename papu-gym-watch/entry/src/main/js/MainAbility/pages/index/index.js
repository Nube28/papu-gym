import vibrator from '@system.vibrator';
import brightness from '@system.brightness';
import config from '../../common/config.js';
import { fetchWatchPlan, fetchWatchDay, postWatchSet, finishWatchSession } from '../../common/api.js';

var WEIGHT_STEP = 2.5;

function roundWeight(value) {
    return Math.round(value * 10) / 10;
}

function formatWeight(value) {
    return roundWeight(value).toFixed(1) + ' kg';
}

function parseDefaultReps(targetReps) {
    if (!targetReps || typeof targetReps !== 'string') {
        return 10;
    }
    var parsed = parseInt(targetReps, 10);
    if (isNaN(parsed) || parsed < 1) {
        return 10;
    }
    return parsed;
}

function formatSeconds(totalSeconds) {
    var safe = totalSeconds < 0 ? 0 : totalSeconds;
    var mins = Math.floor(safe / 60);
    var secs = safe % 60;
    var minStr = mins < 10 ? '0' + mins : '' + mins;
    var secStr = secs < 10 ? '0' + secs : '' + secs;
    return minStr + ':' + secStr;
}

function vibrateOnce(mode) {
    try {
        vibrator.vibrate({
            mode: mode || 'long',
            success: function () {
                console.info('Watch vibrate ok: ' + mode);
            },
            fail: function (data, code) {
                console.error('Watch vibrate fail: code=' + code + ', data=' + data);
            }
        });
    } catch (e) {
        console.error('Watch vibrate exception');
    }
}

function setKeepScreenOnSafe(enabled) {
    try {
        brightness.setKeepScreenOn({
            keepScreenOn: !!enabled,
            success: function () {
                console.info('Watch keepScreenOn=' + (!!enabled));
            },
            fail: function (data, code) {
                console.error('Watch keepScreenOn fail: code=' + code + ', data=' + data);
            }
        });
    } catch (e) {
        console.error('Watch keepScreenOn exception');
    }
}

function buildDayRow(raw, activeDayId) {
    var isCurrent = activeDayId !== null && activeDayId !== undefined && raw.id === activeDayId;
    var count = raw.exCount || 0;
    return {
        id: raw.id,
        n: raw.n || ('Dia ' + raw.id),
        exCount: count,
        badge: isCurrent ? 'EN CURSO' : '',
        meta: count + ' ejercicios'
    };
}

function buildExerciseRow(raw, doneCount) {
    var done = doneCount || 0;
    var lastText = 'Nuevo';
    if (raw.lw !== null && raw.lw !== undefined && raw.lr !== null && raw.lr !== undefined) {
        lastText = roundWeight(Number(raw.lw)).toFixed(1) + 'kg x ' + raw.lr;
    }
    var prefix = raw.asst ? '[A] ' : '';
    return {
        id: raw.id,
        n: raw.n,
        asst: !!raw.asst,
        ts: raw.ts,
        tr: raw.tr,
        rest: raw.rest || 120,
        lw: raw.lw,
        lr: raw.lr,
        done: done,
        doneLabel: done + '/' + raw.ts,
        metaLabel: prefix + raw.ts + 'x' + raw.tr + ' · ' + lastText
    };
}

export default {
    data: {
        viewMode: 'days',
        planTitle: 'Papu Gym',
        planStatusText: 'Cargando plan...',
        days: [],

        dayId: config.DEFAULT_DAY_ID || 1,
        sessionId: null,
        hasActiveSession: false,
        headerTitle: 'Papu Gym',
        statusText: 'Cargando rutina...',
        reloadLabel: 'Recargar',
        hasError: false,
        errorText: '',
        isLoading: false,
        exercises: [],

        selectedIndex: -1,
        selectedId: null,
        selectedName: '',
        selectedAssisted: false,
        selectedTargetSets: 3,
        selectedRestSeconds: 120,
        selectedDoneSets: 0,
        currentWeight: 0,
        currentReps: 10,
        weightDisplay: '0.0 kg',
        repsDisplay: '10 reps',
        setCounterText: 'Set 1/3',
        setFeedback: '',
        isSaving: false,
        saveButtonText: 'Guardar Serie',

        timerLabel: 'DESCANSO',
        timerRemaining: 0,
        timerDisplay: '00:00',
        timerHandle: null,
        alarmHandle: null,
        finishHandle: null,
        crownHandle: null,
        syncHandle: null,
        isSilentSyncing: false,

        confirmSessionText: '',
        finishFeedback: '',
        isFinishing: false,
        finishButtonText: 'Si, terminar'
    },

    onInit: function () {
        this.loadPlan(true);
    },

    onShow: function () {
        if (this.viewMode === 'days') {
            this.activateCrownFor('dayList');
        } else if (this.viewMode === 'list') {
            this.activateCrownFor('exerciseList');
            this.startWatchSync();
            this.syncCurrentDaySilent();
        } else if (this.viewMode === 'set') {
            this.startWatchSync();
            this.syncCurrentDaySilent();
        }
    },

    onHide: function () {
        this.releaseAllCrownFocus();
        this.stopWatchSync();
    },

    onDestroy: function () {
        this.clearRestTimer();
        this.releaseAllCrownFocus();
        this.stopWatchSync();
        setKeepScreenOnSafe(false);
    },

    startWatchSync: function () {
        if (this.syncHandle !== null) {
            return;
        }
        var self = this;
        this.syncHandle = setInterval(function () {
            if (self.viewMode === 'list' || self.viewMode === 'set') {
                self.syncCurrentDaySilent();
            }
        }, 12000);
    },

    stopWatchSync: function () {
        if (this.syncHandle !== null) {
            clearInterval(this.syncHandle);
            this.syncHandle = null;
        }
    },

    syncCurrentDaySilent: function () {
        if (this.isLoading || this.isSaving || this.isFinishing || this.isSilentSyncing || !this.dayId) {
            return;
        }
        this.isSilentSyncing = true;
        var self = this;
        var hadSession = this.sessionId !== null;

        fetchWatchDay(
            this.dayId,
            function (payload) {
                var newSid = payload.sid !== undefined ? payload.sid : null;
                if (hadSession && newSid === null) {
                    self.stopWatchSync();
                    self.sessionId = null;
                    self.hasActiveSession = false;
                    self.exercises = [];
                    self.viewMode = 'days';
                    setTimeout(function () {
                        self.loadPlan(false);
                    }, 0);
                    return;
                }

                self.sessionId = newSid;
                self.hasActiveSession = newSid !== null;
                self.headerTitle = payload.day || self.headerTitle;

                var rawList = payload.ex || [];
                var mapped = [];
                for (var i = 0; i < rawList.length; i++) {
                    var item = rawList[i];
                    var serverDone = (item.dn !== undefined && item.dn !== null) ? Number(item.dn) : 0;
                    mapped.push(buildExerciseRow(item, serverDone));
                    if (self.viewMode === 'set' && self.selectedId === item.id) {
                        self.selectedDoneSets = serverDone;
                        self.refreshSetLabels();
                    }
                }
                self.exercises = mapped;
                self.statusText = mapped.length + ' ejercicios' + (self.sessionId ? ' · Sesion #' + self.sessionId : '');
            },
            function () {
                // Silencioso: ignorar fallo transitorio en polling
            },
            function () {
                self.isSilentSyncing = false;
            }
        );
    },

    setRotationSafe: function (refName, enabled) {
        try {
            var target = this.$refs && this.$refs[refName] ? this.$refs[refName] : null;
            if (target && target.rotation) {
                target.rotation({ focus: !!enabled });
            }
        } catch (e) {
            console.error('Watch crown rotation error on ' + refName);
        }
    },

    releaseAllCrownFocus: function () {
        if (this.crownHandle !== null) {
            clearTimeout(this.crownHandle);
            this.crownHandle = null;
        }
        this.setRotationSafe('dayList', false);
        this.setRotationSafe('exerciseList', false);
    },

    activateCrownFor: function (refName) {
        this.releaseAllCrownFocus();
        var self = this;
        this.crownHandle = setTimeout(function () {
            self.crownHandle = null;
            if ((refName === 'dayList' && self.viewMode === 'days') ||
                (refName === 'exerciseList' && self.viewMode === 'list')) {
                self.setRotationSafe(refName, true);
            }
        }, 120);
    },

    loadPlan: function (autoResumeActive) {
        if (this.isLoading) {
            return;
        }
        this.isLoading = true;
        this.hasError = false;
        this.errorText = '';
        this.planStatusText = 'Conectando...';
        this.reloadLabel = 'Cargando...';

        var self = this;
        var shouldResume = autoResumeActive === true;

        fetchWatchPlan(
            function (payload) {
                self.planTitle = payload.plan || 'El papu plan';
                var activeSid = payload.activeSid !== undefined ? payload.activeSid : null;
                var activeDayId = payload.activeDayId !== undefined ? payload.activeDayId : null;
                var rawDays = payload.days || [];

                var mappedDays = [];
                for (var i = 0; i < rawDays.length; i++) {
                    mappedDays.push(buildDayRow(rawDays[i], activeDayId));
                }
                self.days = mappedDays;
                self.planStatusText = activeSid ? 'Sesion #' + activeSid + ' activa' : 'Elige tu dia';

                if (shouldResume && activeSid !== null && activeDayId !== null) {
                    self.dayId = activeDayId;
                    self.viewMode = 'list';
                    setTimeout(function () {
                        self.loadDay(activeDayId);
                    }, 0);
                    return;
                }

                self.viewMode = 'days';
                self.activateCrownFor('dayList');
            },
            function (errMsg) {
                self.hasError = true;
                self.errorText = errMsg || 'No se pudo cargar el plan';
                self.planStatusText = 'Sin conexion';
            },
            function () {
                self.isLoading = false;
                self.reloadLabel = 'Recargar';
            }
        );
    },

    selectDay: function (index) {
        if (index < 0 || index >= this.days.length) {
            return;
        }
        var chosen = this.days[index];
        this.dayId = chosen.id;
        this.exercises = [];
        this.sessionId = null;
        this.hasActiveSession = false;
        this.viewMode = 'list';
        this.loadDay(chosen.id);
    },

    openDayPicker: function () {
        this.clearRestTimer();
        this.stopWatchSync();
        setKeepScreenOnSafe(false);
        this.viewMode = 'days';
        this.loadPlan(false);
    },

    reloadCurrentDay: function () {
        this.loadDay(this.dayId);
    },

    loadDay: function (targetDayId) {
        if (this.isLoading) {
            return;
        }
        var dayToLoad = targetDayId || this.dayId;
        this.dayId = dayToLoad;
        this.isLoading = true;
        this.hasError = false;
        this.errorText = '';
        this.statusText = 'Conectando...';
        this.reloadLabel = 'Cargando...';

        var self = this;
        var previousDoneById = {};
        for (var i = 0; i < this.exercises.length; i++) {
            previousDoneById[this.exercises[i].id] = this.exercises[i].done || 0;
        }

        fetchWatchDay(
            dayToLoad,
            function (payload) {
                self.dayId = payload.dayId || dayToLoad;
                self.sessionId = payload.sid !== undefined ? payload.sid : null;
                self.hasActiveSession = self.sessionId !== null;
                self.headerTitle = payload.day || 'Rutina';

                var rawList = payload.ex || [];
                var mapped = [];
                for (var j = 0; j < rawList.length; j++) {
                    var item = rawList[j];
                    var serverDone = (item.dn !== undefined && item.dn !== null)
                        ? Number(item.dn)
                        : (self.hasActiveSession ? (previousDoneById[item.id] || 0) : 0);
                    mapped.push(buildExerciseRow(item, serverDone));
                }
                self.exercises = mapped;
                self.statusText = mapped.length + ' ejercicios' + (self.sessionId ? ' · Sesion #' + self.sessionId : '');
                if (self.viewMode === 'list') {
                    self.activateCrownFor('exerciseList');
                    self.startWatchSync();
                }
            },
            function (errMsg) {
                self.hasError = true;
                self.errorText = errMsg || 'No se pudo cargar la rutina';
                self.statusText = 'Sin conexion';
            },
            function () {
                self.isLoading = false;
                self.reloadLabel = 'Recargar';
            }
        );
    },

    selectExercise: function (index) {
        if (index < 0 || index >= this.exercises.length) {
            return;
        }
        var ex = this.exercises[index];
        this.selectedIndex = index;
        this.selectedId = ex.id;
        this.selectedName = ex.n;
        this.selectedAssisted = !!ex.asst;
        this.selectedTargetSets = ex.ts || 3;
        this.selectedRestSeconds = ex.rest || 120;
        this.selectedDoneSets = ex.done || 0;

        if (ex.lw !== null && ex.lw !== undefined) {
            this.currentWeight = roundWeight(Number(ex.lw));
        } else {
            this.currentWeight = ex.asst ? -20.0 : 20.0;
        }

        if (ex.lr !== null && ex.lr !== undefined) {
            this.currentReps = Number(ex.lr);
        } else {
            this.currentReps = parseDefaultReps(ex.tr);
        }

        this.setFeedback = '';
        this.refreshSetLabels();
        this.releaseAllCrownFocus();
        this.viewMode = 'set';
    },

    refreshSetLabels: function () {
        this.weightDisplay = formatWeight(this.currentWeight);
        this.repsDisplay = this.currentReps + ' reps';
        this.setCounterText = 'Set ' + (this.selectedDoneSets + 1) + '/' + this.selectedTargetSets;
    },

    decWeight: function () {
        var next = roundWeight(this.currentWeight - WEIGHT_STEP);
        var minAllowed = this.selectedAssisted ? -200.0 : 0.0;
        if (next < minAllowed) {
            next = minAllowed;
        }
        this.currentWeight = next;
        this.refreshSetLabels();
    },

    incWeight: function () {
        var next = roundWeight(this.currentWeight + WEIGHT_STEP);
        var maxAllowed = this.selectedAssisted ? 200.0 : 500.0;
        if (next > maxAllowed) {
            next = maxAllowed;
        }
        this.currentWeight = next;
        this.refreshSetLabels();
    },

    decReps: function () {
        if (this.currentReps > 1) {
            this.currentReps = this.currentReps - 1;
            this.refreshSetLabels();
        }
    },

    incReps: function () {
        if (this.currentReps < 100) {
            this.currentReps = this.currentReps + 1;
            this.refreshSetLabels();
        }
    },

    saveSet: function () {
        if (this.isSaving || this.selectedId === null) {
            return;
        }
        this.isSaving = true;
        this.saveButtonText = 'Guardando...';
        this.setFeedback = '';

        var payload = {
            sid: this.sessionId,
            did: this.dayId,
            eid: this.selectedId,
            w: roundWeight(this.currentWeight),
            r: this.currentReps,
            wu: false
        };

        var self = this;
        postWatchSet(
            payload,
            function (resp) {
                if (resp && resp.sid) {
                    self.sessionId = resp.sid;
                    self.hasActiveSession = true;
                }
                self.markSetCompletedLocally(payload.w, payload.r);
                self.startRestTimer(self.selectedRestSeconds);
            },
            function (errMsg) {
                self.setFeedback = errMsg || 'Error al guardar';
            },
            function () {
                self.isSaving = false;
                self.saveButtonText = 'Guardar Serie';
            }
        );
    },

    markSetCompletedLocally: function (savedWeight, savedReps) {
        this.selectedDoneSets = this.selectedDoneSets + 1;
        this.refreshSetLabels();

        var updated = [];
        for (var i = 0; i < this.exercises.length; i++) {
            var current = this.exercises[i];
            if (i === this.selectedIndex) {
                var refreshedRaw = {
                    id: current.id,
                    n: current.n,
                    asst: current.asst,
                    ts: current.ts,
                    tr: current.tr,
                    rest: current.rest,
                    lw: savedWeight,
                    lr: savedReps
                };
                updated.push(buildExerciseRow(refreshedRaw, this.selectedDoneSets));
            } else {
                updated.push(current);
            }
        }
        this.exercises = updated;
        this.statusText = updated.length + ' ejercicios' + (this.sessionId ? ' · Sesion #' + this.sessionId : '');
    },

    openFinishConfirm: function () {
        if (!this.sessionId) {
            return;
        }
        this.releaseAllCrownFocus();
        this.stopWatchSync();
        this.finishFeedback = '';
        this.finishButtonText = 'Si, terminar';
        this.confirmSessionText = this.headerTitle + ' · #' + this.sessionId;
        this.viewMode = 'confirmFinish';
    },

    cancelFinishConfirm: function () {
        this.viewMode = 'list';
        this.activateCrownFor('exerciseList');
        this.startWatchSync();
    },

    confirmFinishSession: function () {
        if (this.isFinishing || !this.sessionId) {
            return;
        }
        this.isFinishing = true;
        this.finishButtonText = 'Cerrando...';
        this.finishFeedback = '';

        var self = this;
        finishWatchSession(
            this.sessionId,
            function () {
                self.sessionId = null;
                self.hasActiveSession = false;
                self.exercises = [];
                self.viewMode = 'days';
                self.isFinishing = false;
                self.finishButtonText = 'Si, terminar';
                self.loadPlan(false);
            },
            function (errMsg) {
                self.finishFeedback = errMsg || 'Error al terminar';
            },
            function () {
                self.isFinishing = false;
                self.finishButtonText = 'Si, terminar';
            }
        );
    },

    startRestTimer: function (seconds) {
        this.clearRestTimer();
        this.releaseAllCrownFocus();
        this.stopWatchSync();
        this.timerLabel = 'DESCANSO';
        this.timerRemaining = seconds > 0 ? seconds : 60;
        this.timerDisplay = formatSeconds(this.timerRemaining);
        this.viewMode = 'timer';
        setKeepScreenOnSafe(true);

        var self = this;
        this.timerHandle = setInterval(function () {
            if (self.timerRemaining <= 1) {
                self.onRestTimerElapsed();
            } else {
                self.timerRemaining = self.timerRemaining - 1;
                self.timerDisplay = formatSeconds(self.timerRemaining);
            }
        }, 1000);
    },

    onRestTimerElapsed: function () {
        if (this.timerHandle !== null) {
            clearInterval(this.timerHandle);
            this.timerHandle = null;
        }
        this.timerRemaining = 0;
        this.timerDisplay = '00:00';
        this.timerLabel = 'A ENTRENAR!';

        vibrateOnce('long');
        var self = this;
        this.alarmHandle = setTimeout(function () {
            self.alarmHandle = null;
            vibrateOnce('long');
        }, 700);

        this.finishHandle = setTimeout(function () {
            self.finishHandle = null;
            setKeepScreenOnSafe(false);
            if (self.viewMode === 'timer') {
                self.viewMode = 'set';
                self.startWatchSync();
            }
        }, 2200);
    },

    subRest15: function () {
        var next = this.timerRemaining - 15;
        if (next <= 0) {
            this.onRestTimerElapsed();
            return;
        }
        this.timerRemaining = next;
        this.timerDisplay = formatSeconds(this.timerRemaining);
    },

    addRest15: function () {
        if (this.timerHandle === null && this.viewMode === 'timer') {
            this.startRestTimer(15);
            return;
        }
        this.timerRemaining = this.timerRemaining + 15;
        this.timerDisplay = formatSeconds(this.timerRemaining);
    },

    finishTimer: function () {
        this.clearRestTimer();
        setKeepScreenOnSafe(false);
        this.viewMode = 'set';
        this.startWatchSync();
    },

    backToList: function () {
        this.clearRestTimer();
        setKeepScreenOnSafe(false);
        this.viewMode = 'list';
        this.activateCrownFor('exerciseList');
        this.startWatchSync();
        this.syncCurrentDaySilent();
    },

    clearRestTimer: function () {
        if (this.timerHandle !== null) {
            clearInterval(this.timerHandle);
            this.timerHandle = null;
        }
        if (this.alarmHandle !== null) {
            clearTimeout(this.alarmHandle);
            this.alarmHandle = null;
        }
        if (this.finishHandle !== null) {
            clearTimeout(this.finishHandle);
            this.finishHandle = null;
        }
    }
};
