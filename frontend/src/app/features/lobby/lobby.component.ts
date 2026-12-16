import { Component, computed, inject, OnDestroy, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { Subscription } from 'rxjs';
import { AuthState } from '@core/state/auth.state';
import { MatchService } from '@core/services/match.service';
import { WebSocketService } from '@core/services/websocket.service';
import { ToastService } from '@shared/components/toast/toast.service';
import { ButtonComponent } from '@shared/components/button/button.component';
import { IconComponent } from '@shared/components/icon/icon.component';
import { extractInviteCode } from '@shared/utils/invite.util';
import { GuestMode, GuestPlay, WelcomeComponent } from './welcome.component';
import { I18nService } from '@core/i18n/i18n.service';
import { BotDifficulty, MultiplayerType } from '@core/models/match.model';
import { SegmentedControlComponent, SegmentOption } from '@shared/components/segmented-control/segmented-control.component';

@Component({
  selector: 'app-lobby',
  standalone: true,
  imports: [FormsModule, ButtonComponent, IconComponent, SegmentedControlComponent, WelcomeComponent],
  templateUrl: './lobby.component.html',
  host: { class: 'flex-1 flex flex-col' },
})
export class LobbyComponent implements OnDestroy {
  readonly authState = inject(AuthState);
  readonly t = inject(I18nService).t;
  private readonly matchService = inject(MatchService);
  private readonly wsService = inject(WebSocketService);
  private readonly toast = inject(ToastService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  readonly isSearching = signal<boolean>(false);
  readonly queuePosition = signal<number | null>(null);
  readonly creatingMatch = signal<boolean>(false);
  readonly joiningMatch = signal<boolean>(false);
  readonly creatingBotMatch = signal<boolean>(false);
  readonly botDifficulty = signal<BotDifficulty>('BOT_MEDIUM');
  readonly difficultyOptions = computed<SegmentOption<BotDifficulty>[]>(() => [
    { value: 'BOT_EASY', label: this.t().lobby.difficultyEasy },
    { value: 'BOT_MEDIUM', label: this.t().lobby.difficultyMedium },
    { value: 'BOT_HARD', label: this.t().lobby.difficultyHard },
  ]);

  readonly isGuest = computed(() => this.authState.user()?.userType === 'GUEST');
  readonly roomType = signal<MultiplayerType>('DRONES');
  readonly quickType = signal<MultiplayerType>('DRONES');
  readonly selectedQuickType = computed<MultiplayerType>(() => (this.isGuest() ? 'CLASSIC' : this.quickType()));
  readonly selectedRoomType = computed<MultiplayerType>(() => (this.isGuest() ? 'CLASSIC' : this.roomType()));
  readonly roomTypeOptions = computed<SegmentOption<MultiplayerType>[]>(() => [
    { value: 'CLASSIC', label: this.t().lobby.modeClassic },
    { value: 'DRONES', label: this.t().lobby.modeDrones },
  ]);

  readonly startingAsGuest = signal<GuestMode | null>(null);
  readonly guestShaking = signal<boolean>(false);

  inviteInput = '';
  private matchmakingSub: Subscription | null = null;

  constructor() {
    const joinParam =
      this.route.snapshot.queryParamMap.get('join') ||
      this.route.snapshot.queryParamMap.get('code');
    if (joinParam && !this.authState.isAuthenticated()) {
      this.router.navigate(['/auth'], { queryParams: { returnUrl: this.router.url } });
    } else if (joinParam) {
      this.inviteInput = extractInviteCode(joinParam);
      if (this.inviteInput) {
        this.joinPrivateMatch();
      }
    }
  }

  playAsGuest({ nickname, mode }: GuestPlay): void {
    this.startingAsGuest.set(mode);
    this.authState.guestLogin(nickname).subscribe({
      next: (user) => {
        if (user) {
          if (mode === 'bot') this.playAgainstBot();
          else this.createPrivateMatch();
        } else {
          this.startingAsGuest.set(null);
          this.guestShaking.set(true);
          this.toast.error(this.t().lobby.guestSessionFailed);
        }
      },
      error: (err) => {
        this.startingAsGuest.set(null);
        this.guestShaking.set(true);
        this.toast.error(err?.error?.message || this.t().lobby.guestFailed);
      },
    });
  }

  startMatchmaking(): void {
    const userId = this.authState.userId();
    if (!userId) return;

    this.isSearching.set(true);
    this.queuePosition.set(null);

    this.matchmakingSub?.unsubscribe();
    this.matchmakingSub = this.wsService.watchMatchmaking(userId).subscribe({
      next: (status) => {
        if (status.queuePosition !== undefined && status.queuePosition !== null) {
          this.queuePosition.set(status.queuePosition);
        }
        if (status.inviteToken) {
          this.isSearching.set(false);
          this.toast.success(this.t().lobby.opponentFound);
          this.router.navigate(['/game', status.inviteToken]);
        }
      },
      error: (err) => {
        console.error('Matchmaking error:', err);
        this.cancelMatchmaking();
      },
    });

    this.wsService
      .connect({ 'X-User-Id': userId })
      .then(() => {
        if (!this.isSearching()) return;

        this.matchService.findGame(this.selectedQuickType()).subscribe({
          error: () => {
            this.toast.error(this.t().lobby.queueFailed);
            this.cancelMatchmaking();
          },
        });
      })
      .catch((err) => {
        console.error('Failed to connect to matchmaking socket:', err);
        this.toast.error(this.t().lobby.connectFailed);
        this.cancelMatchmaking();
      });
  }

  cancelMatchmaking(): void {
    this.isSearching.set(false);
    this.queuePosition.set(null);
    this.matchmakingSub?.unsubscribe();
    this.matchmakingSub = null;
    this.wsService.disconnect();
  }

  createPrivateMatch(): void {
    this.creatingMatch.set(true);
    this.matchService.createMatch(this.selectedRoomType()).subscribe({
      next: (res) => {
        this.creatingMatch.set(false);
        this.router.navigate(['/game', res.inviteToken]);
      },
      error: () => {
        this.startingAsGuest.set(null);
        this.creatingMatch.set(false);
        this.toast.error(this.t().lobby.createFailed);
      },
    });
  }

  playAgainstBot(): void {
    this.creatingBotMatch.set(true);
    this.matchService.createBotMatch(this.botDifficulty()).subscribe({
      next: (res) => {
        this.creatingBotMatch.set(false);
        this.router.navigate(['/game', res.inviteToken]);
      },
      error: () => {
        this.startingAsGuest.set(null);
        this.creatingBotMatch.set(false);
        this.toast.error(this.t().lobby.botFailed);
      },
    });
  }

  onInviteInputChange(value: string): void {
    this.inviteInput = extractInviteCode(value);
  }

  joinPrivateMatch(): void {
    const raw = this.inviteInput.trim();
    if (!raw) return;

    const token = extractInviteCode(raw);
    if (!token) {
      this.toast.error(this.t().lobby.invalidCode);
      return;
    }

    this.inviteInput = token;
    this.joiningMatch.set(true);
    this.matchService.joinMatch(token).subscribe({
      next: (res) => {
        this.joiningMatch.set(false);
        this.toast.success(this.t().lobby.joined);
        this.router.navigate(['/game', res.inviteToken]);
      },
      error: (err) => {
        this.joiningMatch.set(false);
        this.toast.error(err.error?.message || this.t().lobby.joinFailed);
      },
    });
  }

  ngOnDestroy(): void {
    this.matchmakingSub?.unsubscribe();
  }
}
