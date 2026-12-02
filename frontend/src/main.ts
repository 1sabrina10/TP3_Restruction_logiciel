/** Point d'entrée, et uniquement cela. */
import { bootstrapApplication } from '@angular/platform-browser';

import { App } from './app/app';
import { appConfig } from './app/app.config';
import { demarrerTelemetrie } from './app/core/telemetrie';

demarrerTelemetrie();
bootstrapApplication(App, appConfig).catch((err) => console.error(err));
