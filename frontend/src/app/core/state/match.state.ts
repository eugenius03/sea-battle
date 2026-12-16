import { computed, Injectable, signal } from '@angular/core';
import { GameInfoResponse, ShipResponse } from '@core/models/game.model';
import { MatchStatus, MatchType } from '@core/models/match.model';

@Injectable({ providedIn: 'root' })
export class MatchState {
  readonly inviteToken = signal<string>('');
  readonly matchPlayerId = signal<string>('');
  readonly matchStatus = signal<MatchStatus>('WAITING');
  readonly matchType = signal<MatchType | null>(null);
  readonly dronesEnabled = computed(() => this.matchType() !== 'CLASSIC');
  readonly currentTurnPlayerId = signal<string | null>(null);
  readonly isItMyTurn = computed(
    () =>
      this.currentTurnPlayerId() !== null && this.currentTurnPlayerId() === this.matchPlayerId(),
  );
  readonly isOpponentConnected = signal<boolean>(false);
  readonly isOpponentReady = signal<boolean>(false);
  readonly isPlayerReady = signal<boolean>(false);
  readonly winnerPlayerId = signal<string | null>(null);
  readonly winnerShips = signal<ShipResponse[]>([]);
  readonly rematchRequestedByOpponent = signal<boolean>(false);
  readonly rematchAgreedToken = signal<string | null>(null);

  applyGameInfo(info: GameInfoResponse): void {
    const resolvedStatus =
      info.matchStatus === 'WAITING' && this.isOpponentConnected() ? 'PLANNING' : info.matchStatus;
    this.matchStatus.set(resolvedStatus);
    this.matchPlayerId.set(info.matchPlayerId);
    this.matchType.set(info.matchType ?? null);
    this.currentTurnPlayerId.set(info.currentTurnPlayerId);
    if (info.matchStatus === 'FINISHED' && info.currentTurnPlayerId) {
      this.winnerPlayerId.set(info.currentTurnPlayerId);
    }
  }

  reset(): void {
    this.inviteToken.set('');
    this.matchPlayerId.set('');
    this.matchStatus.set('WAITING');
    this.matchType.set(null);
    this.currentTurnPlayerId.set(null);
    this.isOpponentConnected.set(false);
    this.isOpponentReady.set(false);
    this.isPlayerReady.set(false);
    this.winnerPlayerId.set(null);
    this.winnerShips.set([]);
    this.rematchRequestedByOpponent.set(false);
    this.rematchAgreedToken.set(null);
  }
}
