import { Component, computed, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { RoutingInfo } from '../router/routing-info';
import { Exchange } from './chat-store';
import { renderMarkdown } from './markdown';
import { Waiting } from './waiting';

/** Eine Anfrage mit ihrer Antwort und dem Routingentscheid. */
@Component({
  selector: 'app-exchange',
  imports: [MatIconModule, RoutingInfo, Waiting],
  templateUrl: './exchange-view.html',
  styleUrl: './exchange-view.scss',
})
export class ExchangeView {
  readonly exchange = input.required<Exchange>();
  protected readonly answerHtml = computed(() =>
    renderMarkdown(this.exchange().response?.answer ?? ''),
  );
}
