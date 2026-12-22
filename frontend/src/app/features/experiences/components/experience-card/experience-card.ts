import { DurationPipe } from '../../duration.pipe';
import { ChangeDetectionStrategy, Component, EventEmitter, Input, Output } from '@angular/core';
import { Experience } from '../../experience';
import { experienceCover } from '../../experience-cover';

@Component({
  selector: 'app-experience-card',
  imports: [DurationPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './experience-card.html',
  styleUrl: './experience-card.css',
})
export class ExperienceCard {
  protected readonly experienceCover = experienceCover;
  @Input({ required: true }) experience!: Experience;
  @Output() readonly explore = new EventEmitter<string>();
}
