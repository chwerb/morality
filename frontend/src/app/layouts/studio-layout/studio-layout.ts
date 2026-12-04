import { Component } from '@angular/core';
import { StudioAccount } from './studio-account';
import { RouterOutlet, RouterLink, RouterLinkActive } from '@angular/router';

@Component({
  selector: 'app-studio-layout',
  standalone: true,
  imports: [StudioAccount, RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './studio-layout.html',
  styleUrl: './studio-layout.css',
})
export class StudioLayout {}
