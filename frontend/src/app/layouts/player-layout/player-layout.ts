import { Component } from '@angular/core';
import {
  RouterOutlet,
  RouterLink
} from '@angular/router';

@Component({
  selector: 'app-player-layout',
  standalone: true,
  imports: [RouterOutlet, RouterLink],
  templateUrl: './player-layout.html',
  styleUrl: './player-layout.css'
})
export class PlayerLayout {}
