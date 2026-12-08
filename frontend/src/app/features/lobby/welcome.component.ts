import { Component, input, output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ButtonComponent } from '@shared/components/button/button.component';
import { IconComponent } from '@shared/components/icon/icon.component';
import { generateGuestNickname } from '@shared/utils/guest-nickname.util';
import { DemoBoardComponent } from './demo-board.component';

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
})
export class WelcomeComponent {
  readonly loading = input<GuestMode | null>(null);
  readonly play = output<GuestPlay>();

  nickname = generateGuestNickname();

  reroll(): void {
    this.nickname = generateGuestNickname();
  }

  submit(mode: GuestMode): void {
    const nickname = this.nickname.trim();
    if (nickname && !this.loading()) this.play.emit({ nickname, mode });
  }
}
