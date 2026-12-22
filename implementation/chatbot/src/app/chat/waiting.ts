import { Component, DestroyRef, inject, input, signal } from '@angular/core';
import { MatProgressBarModule } from '@angular/material/progress-bar';

/** Wartehinweis mit verstrichener Zeit; der Router liefert die Antwort am Stück. */
@Component({
  selector: 'app-waiting',
  imports: [MatProgressBarModule],
  template: `
    <div role="status">{{ dryRun() ? 'Wird geprüft' : 'Wird geprüft und beantwortet' }}</div>
    <span class="time" aria-hidden="true">{{ seconds() }} s</span>
    <mat-progress-bar mode="indeterminate" aria-label="Anfrage läuft" />
  `,
  styles: `
    :host {
      display: grid;
      grid-template-columns: 1fr auto;
      gap: 0.5rem;
      color: var(--mat-sys-on-surface-variant);
    }
    .time {
      font-variant-numeric: tabular-nums;
    }
    mat-progress-bar {
      grid-column: 1 / -1;
    }
  `,
})
export class Waiting {
  readonly dryRun = input(false);
  protected readonly seconds = signal(0);

  constructor() {
    const start = Date.now();
    const timer = setInterval(
      () => this.seconds.set(Math.floor((Date.now() - start) / 1000)),
      1000,
    );
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }
}
