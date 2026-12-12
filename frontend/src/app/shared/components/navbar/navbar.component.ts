import { Component, inject } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AuthState } from '@core/state/auth.state';
import { IconComponent } from '../icon/icon.component';
import { ButtonComponent } from '../button/button.component';
import { I18nService } from '@core/i18n/i18n.service';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [NgTemplateOutlet, RouterLink, IconComponent, ButtonComponent],
  templateUrl: './navbar.component.html',
  styles: [
    `
      @keyframes lang-pop {
        0% {
          transform: scale(0.6);
          opacity: 0;
        }
        60% {
          transform: scale(1.15);
          opacity: 1;
        }
        100% {
          transform: scale(1);
        }
      }
      .lang-label {
        animation: lang-pop 0.25s ease-out;
      }
      :host {
        display: block;
        height: 3.5rem;
        flex-shrink: 0;
      }
    `,
  ],
})
export class NavbarComponent {
  readonly authState = inject(AuthState);
  readonly i18n = inject(I18nService);

  toggleLanguage(): void {
    this.i18n.setLanguage(this.i18n.language() === 'en' ? 'uk' : 'en');
  }

  onSignOut(): void {
    this.authState.logout();
  }
}
