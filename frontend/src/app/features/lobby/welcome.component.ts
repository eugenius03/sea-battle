import { Component, inject, input, output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ButtonComponent } from '@shared/components/button/button.component';
import { IconComponent } from '@shared/components/icon/icon.component';
import { generateGuestNickname } from '@shared/utils/guest-nickname.util';
import { DemoBoardComponent } from './demo-board.component';
import { I18nService } from '@core/i18n/i18n.service';
import { SHIP_DEFINITIONS } from '@core/models/game.model';

export type GuestMode = 'bot' | 'friend';

export interface GuestPlay {
  nickname: string;
  mode: GuestMode;
}

@Component({
  selector: 'app-welcome',
  standalone: true,
  imports: [FormsModule, RouterLink, ButtonComponent, IconComponent, DemoBoardComponent],
  templateUrl: './welcome.component.html',
  styleUrl: './welcome.component.css',
})
export class WelcomeComponent {
  readonly loading = input<GuestMode | null>(null);
  readonly shaking = input<boolean>(false);
  readonly play = output<GuestPlay>();
  readonly shaken = output<void>();

  readonly t = inject(I18nService).t;
  nickname = '';

  readonly fleetRows = Object.values(SHIP_DEFINITIONS).map((ship) =>
    Array.from({ length: ship.allowedCount }, () => Array<number>(ship.size).fill(0)),
  );
  readonly scanCells = Array<number>(9).fill(0);
  readonly strikeCells = [true, false, true, false, true, false, true, false, false];

  reroll(): void {
    this.nickname = generateGuestNickname();
  }

  playFromBottom(input: HTMLInputElement): void {
    if (this.nickname.trim()) {
      this.submit('bot');
    } else {
      input.focus();
    }
  }

  submit(mode: GuestMode): void {
    const nickname = this.nickname.trim();
    if (nickname && !this.loading()) this.play.emit({ nickname, mode });
  }
}
