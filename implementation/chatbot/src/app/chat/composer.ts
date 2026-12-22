import { TextFieldModule } from '@angular/cdk/text-field';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { ChatStore } from './chat-store';

@Component({
  selector: 'app-composer',
  imports: [
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSlideToggleModule,
    TextFieldModule,
  ],
  templateUrl: './composer.html',
  styleUrl: './composer.scss',
})
export class Composer {
  protected readonly store = inject(ChatStore);
  protected readonly text = signal('');
  protected readonly dryRun = signal(false);

  protected send(): void {
    if (this.store.send(this.text(), this.dryRun())) {
      this.text.set('');
    }
  }

  /** Enter sendet, Shift+Enter macht einen Zeilenumbruch. */
  protected onEnter(event: Event): void {
    const e = event as KeyboardEvent;
    if (e.shiftKey || e.isComposing) {
      return;
    }
    e.preventDefault();
    this.send();
  }
}
