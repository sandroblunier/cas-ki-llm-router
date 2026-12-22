import { Component, computed, input } from '@angular/core';
import { MatExpansionModule } from '@angular/material/expansion';
import { MatIconModule } from '@angular/material/icon';
import { LEVEL_NAMES, describeRouting } from './routing-text';
import { PRIVACY_LEVELS, RouteResponse } from './route.model';

/** Routingentscheid: Stufe, Route, Modell und Grund; Einzelheiten aufklappbar. */
@Component({
  selector: 'app-routing-info',
  imports: [MatExpansionModule, MatIconModule],
  templateUrl: './routing-info.html',
  styleUrl: './routing-info.scss',
  host: {
    '[class.cloud]': 'text().cloud && !text().problem',
    '[class.problem]': 'text().problem',
  },
})
export class RoutingInfo {
  readonly response = input.required<RouteResponse>();

  protected readonly levels = PRIVACY_LEVELS;
  protected readonly levelNames = LEVEL_NAMES;
  protected readonly text = computed(() => describeRouting(this.response()));
  protected readonly icon = computed(() =>
    this.response().status === 'ERROR' ? 'warning' : this.text().cloud ? 'cloud' : 'local',
  );

  protected probability(level: (typeof PRIVACY_LEVELS)[number]): number | undefined {
    return this.response().reasons.privacyProbabilities?.[level];
  }

  protected percent(p: number): string {
    // Abrunden, damit z. B. 0.9496 nicht als 95 % (und damit über der Schwelle) erscheint
    return (Math.floor(p * 1000 + 1e-9) / 10).toFixed(1) + ' %';
  }

  protected duration(ms: number): string {
    return ms < 1000 ? `${ms} ms` : `${(ms / 1000).toFixed(1)} s`;
  }
}
