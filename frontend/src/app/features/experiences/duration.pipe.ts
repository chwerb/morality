import { Pipe, PipeTransform } from '@angular/core';

@Pipe({ name: 'duration' })
export class DurationPipe implements PipeTransform {
  transform(minutes: number | null, compact = false): string {
    if (minutes === null) return '';
    const unit = compact ? 'min' : minutes === 1 ? 'minute' : 'minutes';
    return `${minutes} ${unit}`;
  }
}
