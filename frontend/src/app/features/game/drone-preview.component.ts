import { Component, computed, inject, input, signal } from '@angular/core';
import { IconComponent } from '@shared/components/icon/icon.component';
import { I18nService } from '@core/i18n/i18n.service';
import { MoveType } from '@core/models/move.model';

type DroneType = Exclude<MoveType, 'STANDARD'>;

interface DronePreview {
  id: string;
  effect: 'reveal' | 'strike';
  area: string[];
  ships: string[];
  strikes: string[];
  caption: 'radarPreview' | 'attackPreview';
}

const GRID = 5;
const SQUARE = ['1,1', '2,1', '3,1', '1,2', '2,2', '3,2', '1,3', '2,3', '3,3'];
const SHIP = ['2,1', '2,2', '2,3'];

const PREVIEWS: Record<DroneType, DronePreview> = {
  SURVEILLANCE_DRONE: {
    id: 'radar',
    effect: 'reveal',
    area: SQUARE,
    ships: SHIP,
    strikes: [],
    caption: 'radarPreview',
  },
  ATTACK_DRONE: {
    id: 'attack',
    effect: 'strike',
    area: SQUARE,
    ships: SHIP,
    strikes: ['2,1', '1,3', '2,3', '3,2'],
    caption: 'attackPreview',
  },
};

const storageKey = (id: string) => `drone-preview-closed-${id}`;

function wasClosed(id: string): boolean {
  try {
    return localStorage.getItem(storageKey(id)) === '1';
  } catch {
    return false;
  }
}

@Component({
  selector: 'app-drone-preview',
  standalone: true,
  imports: [IconComponent],
  host: { class: 'group relative block', tabindex: '-1' },
  template: `
    <ng-content></ng-content>
    <div
      role="tooltip"
      [id]="preview().id + '-preview'"
      class="popup pointer-events-none absolute bottom-full z-30 mb-3 hidden md:bottom-auto md:top-full md:mb-0 md:mt-3 [@media(hover:hover)]:group-hover:block [@media(hover:none)]:group-focus:block group-has-[:focus-visible]:block"
      [class]="align() === 'end' ? 'right-0' : 'left-1/2 -translate-x-1/2'"
      [class.touch-preview]="selected()"
      [class.closed]="closed()"
    >
      <div
        class="relative w-48 border-2 border-black bg-white p-2.5 shadow-[4px_4px_0px_#000] text-left text-black"
      >
        <button
          type="button"
          class="close pointer-events-auto absolute -right-3 -top-3 z-20 size-8 items-center justify-center border-2 border-black bg-white shadow-[2px_2px_0px_#000] cursor-pointer"
          [attr.aria-label]="t().game.close"
          (click)="close()"
        >
          <app-icon name="close" [size]="14"></app-icon>
        </button>
        <div class="mx-auto grid w-fit grid-cols-5 pl-0.5 pt-0.5" aria-hidden="true">
          @for (cell of cells(); track $index) {
            <span
              class="relative -ml-0.5 -mt-0.5 flex size-7 items-center justify-center border-2"
              [class]="
                cell.zone ? 'z-10 border-black bg-white' : 'border-neutral-300 bg-neutral-50'
              "
            >
              @if (preview().effect === 'reveal') {
                @if (cell.zone) {
                  <span
                    class="sweep absolute inset-0 bg-cyan-200"
                    [style.animation-delay.ms]="cell.x * 200"
                  ></span>
                  @if (cell.ship) {
                    <span class="reveal relative size-3.5 bg-cyan-700"></span>
                  }
                }
              } @else if (cell.strike) {
                <span
                  class="strike absolute inset-0 flex items-center justify-center"
                  [class.bg-red-500]="cell.ship"
                >
                  @if (!cell.ship) {
                    <span class="size-2 bg-neutral-500"></span>
                  }
                </span>
              }
            </span>
          }
        </div>
        <p class="mt-2 text-xs font-bold leading-snug normal-case">
          {{ t().game[preview().caption] }}
        </p>
      </div>
    </div>
  `,
  styles: `
    .close {
      display: none;
    }

    @media (hover: none) {
      .close {
        display: flex;
      }

      .popup.touch-preview {
        display: block;
      }

      .popup.closed {
        display: none;
      }
    }

    .sweep {
      opacity: 0;
      animation: sweep 3s steps(3) infinite;
    }

    .reveal {
      opacity: 0;
      animation: reveal 3s steps(1) infinite;
    }

    .strike {
      opacity: 0;
      animation: strike 3s steps(1) infinite;
    }

    @keyframes sweep {
      15% {
        opacity: 1;
      }
      35% {
        opacity: 0;
      }
    }

    @keyframes reveal {
      30%,
      80% {
        opacity: 1;
      }
    }

    @keyframes strike {
      25%,
      75% {
        opacity: 1;
      }
    }

    @media (prefers-reduced-motion: reduce) {
      .sweep,
      .strike,
      .reveal {
        animation: none;
      }

      .strike,
      .reveal {
        opacity: 1;
      }
    }
  `,
})
export class DronePreviewComponent {
  readonly type = input.required<DroneType>();
  readonly selected = input(false);
  readonly align = input<'center' | 'end'>('center');
  readonly t = inject(I18nService).t;

  readonly preview = computed(() => PREVIEWS[this.type()]);
  readonly cells = computed(() => {
    const { area, ships, strikes } = this.preview();
    return Array.from({ length: GRID * GRID }, (_, i) => {
      const x = i % GRID;
      const key = `${x},${Math.floor(i / GRID)}`;
      return {
        x,
        zone: area.includes(key),
        ship: ships.includes(key),
        strike: strikes.includes(key),
      };
    });
  });

  private readonly justClosed = signal(false);
  readonly closed = computed(() => this.justClosed() || wasClosed(this.preview().id));

  close(): void {
    this.justClosed.set(true);
    try {
      localStorage.setItem(storageKey(this.preview().id), '1');
    } catch {}
  }
}
