import { Component, computed, inject, signal } from '@angular/core';
import { BoardCell, SHIP_DEFINITIONS } from '@core/models/game.model';
import { BoardComponent } from '@shared/components/board/board.component';
import { ButtonComponent } from '@shared/components/button/button.component';
import { cellKey, GRID_SIZE } from '@shared/utils/board.util';
import { I18nService } from '@core/i18n/i18n.service';

function randomFleet(): string[][] {
  const sizes = Object.values(SHIP_DEFINITIONS).flatMap((d) =>
    Array<number>(d.allowedCount).fill(d.size),
  );
  const blocked = new Set<string>();
  const fleet: string[][] = [];

  while (fleet.length < sizes.length) {
    const size = sizes[fleet.length];
    const horizontal = Math.random() < 0.5;
    const x = Math.floor(Math.random() * (GRID_SIZE - (horizontal ? size - 1 : 0)));
    const y = Math.floor(Math.random() * (GRID_SIZE - (horizontal ? 0 : size - 1)));
    const cells = Array.from({ length: size }, (_, i) => ({
      x: horizontal ? x + i : x,
      y: horizontal ? y : y + i,
    }));
    if (cells.some((c) => blocked.has(cellKey(c.x, c.y)))) continue;

    for (const c of cells) {
      for (let dx = -1; dx <= 1; dx++) {
        for (let dy = -1; dy <= 1; dy++) blocked.add(cellKey(c.x + dx, c.y + dy));
      }
    }
    fleet.push(cells.map((c) => cellKey(c.x, c.y)));
  }

  return fleet;
}

@Component({
  selector: 'app-demo-board',
  standalone: true,
  imports: [BoardComponent, ButtonComponent],
  template: `
    <div class="flex flex-col items-center gap-3">
      <app-board
        boardId="demo-board"
        [title]="t().demo.title"
        [badge]="shipsLeft() ? i18n.plural(t().demo.shipsLeft, shipsLeft()) : t().demo.destroyed"
        [cells]="cells()"
        (cellClick)="fire($event)"
      ></app-board>
      <app-button variant="secondary" size="sm" (clicked)="reset()">{{
        t().demo.newFleet
      }}</app-button>
    </div>
  `,
})
export class DemoBoardComponent {
  readonly i18n = inject(I18nService);
  readonly t = this.i18n.t;
  private readonly fleet = signal(randomFleet());
  private readonly shots = signal<string[]>([]);

  private readonly sunkShips = computed(() => {
    const shots = new Set(this.shots());
    return this.fleet().filter((ship) => ship.every((key) => shots.has(key)));
  });

  readonly shipsLeft = computed(() => this.fleet().length - this.sunkShips().length);

  readonly cells = computed<BoardCell[]>(() => {
    const shots = new Set(this.shots());
    const last = this.shots().at(-1);
    const shipKeys = new Set(this.fleet().flat());
    const sunkShips = this.sunkShips();
    const sunkKeys = new Set(sunkShips.flat());
    const justSunk = new Set(sunkShips.find((ship) => ship.includes(last ?? '')) ?? []);

    return Array.from({ length: GRID_SIZE * GRID_SIZE }, (_, i) => {
      const x = i % GRID_SIZE;
      const y = Math.floor(i / GRID_SIZE);
      const key = cellKey(x, y);
      const isShot = shots.has(key);
      const isHit = isShot && shipKeys.has(key);
      return {
        x,
        y,
        key,
        isHit,
        isMiss: isShot && !isHit,
        isSunk: sunkKeys.has(key),
        isInactive: isShot,
        isRecentSunk: justSunk.has(key),
        isRecentMove: isHit && key === last && !justSunk.has(key),
      };
    });
  });

  fire(cell: BoardCell): void {
    if (!this.shipsLeft() || this.shots().includes(cell.key)) return;
    this.shots.update((prev) => [...prev, cell.key]);
  }

  reset(): void {
    this.shots.set([]);
    this.fleet.set(randomFleet());
  }
}
