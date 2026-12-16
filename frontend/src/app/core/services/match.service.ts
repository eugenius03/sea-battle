import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { BotDifficulty, MatchDetailsResponse, MatchHistoryResponse, MatchResponse, MultiplayerType } from '@core/models/match.model';

@Injectable({
  providedIn: 'root',
})
export class MatchService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/match`;

  createMatch(matchType: MultiplayerType): Observable<MatchResponse> {
    return this.http.post<MatchResponse>(
      `${this.baseUrl}/create`,
      {},
      { params: { matchType }, withCredentials: true },
    );
  }

  createBotMatch(difficulty: BotDifficulty): Observable<MatchResponse> {
    return this.http.post<MatchResponse>(
      `${this.baseUrl}/bot`,
      {},
      { params: { difficulty }, withCredentials: true },
    );
  }

  joinMatch(inviteToken: string): Observable<MatchResponse> {
    return this.http.post<MatchResponse>(
      `${this.baseUrl}/join`,
      {},
      {
        params: { inviteToken },
        withCredentials: true,
      },
    );
  }

  rematch(inviteToken: string): Observable<MatchResponse> {
    return this.http.post<MatchResponse>(
      `${this.baseUrl}/${inviteToken}/rematch`,
      {},
      { withCredentials: true },
    );
  }

  findGame(matchType: MultiplayerType): Observable<void> {
    return this.http.post<void>(
      `${this.baseUrl}/find`,
      {},
      { params: { matchType }, withCredentials: true },
    );
  }

  getMatchHistory(username: string, page = 0, size = 10): Observable<MatchHistoryResponse[]> {
    const params = new HttpParams().set('page', page.toString()).set('size', size.toString());
    return this.http.get<MatchHistoryResponse[]>(
      `${this.baseUrl}/history/${encodeURIComponent(username)}`,
      {
        params,
        withCredentials: true,
      },
    );
  }

  getMatch(inviteToken: string): Observable<MatchDetailsResponse> {
    return this.http.get<MatchDetailsResponse>(
      `${this.baseUrl}/${encodeURIComponent(inviteToken)}`,
      {
        withCredentials: true,
      },
    );
  }
}
