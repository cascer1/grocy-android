/*
 * This file is part of Grocy Android.
 *
 * Grocy Android is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Grocy Android is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Grocy Android. If not, see http://www.gnu.org/licenses/.
 *
 * Copyright (c) 2020-2024 by Patrick Zedler and Dominic Zedler
 * Copyright (c) 2024-2025 by Patrick Zedler
 */

package eu.vobar.grocy.fragment.bottomSheetDialog;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.PreferenceManager;
import com.google.android.material.datepicker.MaterialDatePicker;
import eu.vobar.grocy.Constants.ARGUMENT;
import eu.vobar.grocy.R;
import eu.vobar.grocy.activity.MainActivity;
import eu.vobar.grocy.databinding.FragmentBottomsheetChoreEntryBinding;
import eu.vobar.grocy.helper.DownloadHelper;
import eu.vobar.grocy.model.Chore;
import eu.vobar.grocy.model.ChoreDetails;
import eu.vobar.grocy.model.ChoreEntry;
import eu.vobar.grocy.util.DateUtil;
import eu.vobar.grocy.util.NumUtil;
import eu.vobar.grocy.util.ResUtil;
import eu.vobar.grocy.util.UiUtil;
import eu.vobar.grocy.util.VersionUtil;

public class ChoreEntryBottomSheet extends BaseBottomSheetDialogFragment {

  private final static String TAG = ChoreEntryBottomSheet.class.getSimpleName();

  private MainActivity activity;
  private FragmentBottomsheetChoreEntryBinding binding;

  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      ViewGroup container,
      Bundle savedInstanceState
  ) {
    binding = FragmentBottomsheetChoreEntryBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);

    activity = (MainActivity) getActivity();
    assert activity != null;

    Bundle bundle = getArguments();
    Chore chore = bundle != null ? bundle.getParcelable(ARGUMENT.CHORE) : null;
    ChoreEntry choreEntry = bundle != null ? bundle.getParcelable(ARGUMENT.CHORE_ENTRY) : null;
    if (chore == null || choreEntry == null) {
      dismiss();
      return;
    }

    SharedPreferences sharedPrefs = PreferenceManager.getDefaultSharedPreferences(activity);
    DateUtil dateUtil = new DateUtil(activity);
    DownloadHelper dlHelper = new DownloadHelper(activity, TAG);

    binding.name.setText(getString(R.string.property_name), chore.getName());
    if (chore.getDescription() == null || chore.getDescription().trim().isEmpty()) {
      binding.cardDescription.setVisibility(View.GONE);
    } else {
      binding.cardDescription.setText(chore.getDescription());
    }

    binding.toolbar.getMenu().clear();

    binding.buttonTrackToday.setOnClickListener(v -> {
      activity.getCurrentFragment().trackChoreExecutedToday(choreEntry);
      dismiss();
    });

    binding.buttonTrackOnDate.setOnClickListener(v -> {
      showDatePicker(date -> {
        activity.getCurrentFragment().trackChoreExecutedOnDate(choreEntry, date);
        dismiss();
      });
    });

    binding.buttonSkip.setOnClickListener(v -> {
      activity.getCurrentFragment().skipChoreExecution(choreEntry);
      dismiss();
    });

    binding.buttonReschedule.setOnClickListener(v -> {
      showDatePicker(date -> {
        activity.getCurrentFragment().rescheduleChoreOnDate(choreEntry, date);
        dismiss();
      });
    });

    ChoreDetails.getChoreDetails(dlHelper, chore.getId(), choreDetails -> {
      binding.trackedCount.setText(
          getString(R.string.property_tracked_count),
          String.valueOf(choreDetails.getTrackedCount())
      );
      if (NumUtil.isStringDouble(choreDetails.getAverageExecutionFrequencyHours())) {
        double avgFreq = NumUtil.toDouble(choreDetails.getAverageExecutionFrequencyHours());
        int avgFreqDays = (int) Math.round(avgFreq / 24);
        binding.averageExecutionFrequency.setText(
            getString(R.string.property_average_execution_frequency),
            dateUtil.getHumanDuration(avgFreqDays)
        );
      } else {
        binding.averageExecutionFrequency.setText(
            getString(R.string.property_average_execution_frequency),
            getString(R.string.subtitle_none)
        );
      }

      binding.lastTracked.setText(
          getString(R.string.property_last_tracked),
          chore.getTrackDateOnlyBoolean()
              ? dateUtil.getLocalizedDate(choreDetails.getLastTracked(), DateUtil.FORMAT_SHORT)
              : dateUtil.getLocalizedDate(choreDetails.getLastTracked(), DateUtil.FORMAT_SHORT_WITH_TIME),
          dateUtil.getHumanForDaysFromNow(choreDetails.getLastTracked())
      );
      if (choreDetails.getLastDoneBy() != null) {
        binding.lastDoneBy.setText(
            getString(R.string.property_last_done_by),
            choreDetails.getLastDoneBy().getUserName()
        );
      }
    }).perform(dlHelper.getUuid());
  }

  @Override
  public void applyBottomInset(int bottom) {
    binding.linearContainerScroll.setPadding(
        binding.linearContainerScroll.getPaddingLeft(),
        binding.linearContainerScroll.getPaddingTop(),
        binding.linearContainerScroll.getPaddingRight(),
        UiUtil.dpToPx(activity, 8) + bottom
    );
  }

  @NonNull
  @Override
  public String toString() {
    return TAG;
  }

  private void showDatePicker(OnDateSelectedListener listener) {
    MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
        .setTitleText(R.string.property_next_estimated_tracking)
        .setSelection(MaterialDatePicker.todayInUtcMilliseconds())
        .setTheme(R.style.ThemeOverlay_Grocy_DatePicker)
        .build();
    picker.addOnPositiveButtonClickListener(selection -> {
      String date = DateUtil.DATE_FORMAT.format(selection);
      listener.onDateSelected(date);
    });
    picker.show(getChildFragmentManager(), "DATE_PICKER");
  }

  interface OnDateSelectedListener {
    void onDateSelected(String date);
  }
}
