import { Component, effect, ElementRef, inject, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { ChatStore } from './chat/chat-store';
import { Composer } from './chat/composer';
import { ExchangeView } from './chat/exchange-view';

@Component({
  selector: 'app-root',
  imports: [Composer, ExchangeView, MatButtonModule, MatIconModule],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
  protected readonly store = inject(ChatStore);
  private readonly scroller = viewChild.required<ElementRef<HTMLElement>>('scroller');

  constructor() {
    // Neue Anfragen und Antworten in den sichtbaren Bereich holen
    effect(() => {
      const count = this.store.exchanges().length;
      if (count > 0) {
        requestAnimationFrame(() => {
          const last = this.scroller().nativeElement.querySelector('app-exchange:last-of-type');
          last?.scrollIntoView?.({ block: 'start' });
        });
      }
    });
  }
}
