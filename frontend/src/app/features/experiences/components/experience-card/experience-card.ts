import { ChangeDetectionStrategy, Component, EventEmitter, Input, Output } from '@angular/core';
import { Experience } from '../../experience';

@Component({
  selector: 'app-experience-card',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './experience-card.html',
  styleUrl: './experience-card.css',
})
export class ExperienceCard {
  @Input({ required: true }) experience!: Experience;
  @Output() readonly explore = new EventEmitter<string>();
}
