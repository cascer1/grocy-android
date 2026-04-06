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

package eu.vobar.grocy.fragment;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.res.ResourcesCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ItemTouchHelper;
import com.google.android.material.datepicker.MaterialDatePicker;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;
import eu.vobar.grocy.Constants.ARGUMENT;
import eu.vobar.grocy.R;
import eu.vobar.grocy.activity.MainActivity;
import eu.vobar.grocy.adapter.ChoreEntryAdapter;
import eu.vobar.grocy.adapter.ChoreEntryAdapter.ChoreEntryAdapterListener;
import eu.vobar.grocy.behavior.AppBarBehavior;
import eu.vobar.grocy.behavior.SystemBarBehavior;
import eu.vobar.grocy.databinding.FragmentChoresBinding;
import eu.vobar.grocy.fragment.bottomSheetDialog.ChoreEntryBottomSheet;
import eu.vobar.grocy.helper.InfoFullscreenHelper;
import eu.vobar.grocy.model.Chore;
import eu.vobar.grocy.model.ChoreEntry;
import eu.vobar.grocy.model.Event;
import eu.vobar.grocy.model.InfoFullscreen;
import eu.vobar.grocy.model.SnackbarMessage;
import eu.vobar.grocy.util.ClickUtil;
import eu.vobar.grocy.util.DateUtil;
import eu.vobar.grocy.util.ResUtil;
import eu.vobar.grocy.util.UiUtil;
import eu.vobar.grocy.util.ViewUtil;
import eu.vobar.grocy.viewmodel.ChoresViewModel;

public class ChoresFragment extends BaseFragment implements ChoreEntryAdapterListener {

  private final static String TAG = ChoresFragment.class.getSimpleName();

  private MainActivity activity;
  private ChoresViewModel viewModel;
  private AppBarBehavior appBarBehavior;
  private ClickUtil clickUtil;
  private ItemTouchHelper itemTouchHelper;
  private FragmentChoresBinding binding;
  private InfoFullscreenHelper infoFullscreenHelper;

  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      ViewGroup container,
      Bundle savedInstanceState
  ) {
    binding = FragmentChoresBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();

    if (infoFullscreenHelper != null) {
      infoFullscreenHelper.destroyInstance();
      infoFullscreenHelper = null;
    }
    if (binding != null) {
      binding.recycler.animate().cancel();
      binding.recycler.setAdapter(null);
      binding = null;
    }
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    activity = (MainActivity) requireActivity();
    viewModel = new ViewModelProvider(this, new ChoresViewModel.ChoresViewModelFactory(
        activity.getApplication(),
        ChoresFragmentArgs.fromBundle(requireArguments())
    )).get(ChoresViewModel.class);
    binding.setViewModel(viewModel);
    binding.setActivity(activity);
    binding.setFragment(this);
    binding.setLifecycleOwner(getViewLifecycleOwner());

    infoFullscreenHelper = new InfoFullscreenHelper(binding.frame);
    clickUtil = new ClickUtil();

    SystemBarBehavior systemBarBehavior = new SystemBarBehavior(activity);
    systemBarBehavior.setAppBar(binding.appBar);
    systemBarBehavior.setContainer(binding.swipe);
    systemBarBehavior.setRecycler(binding.recycler);
    systemBarBehavior.applyAppBarInsetOnContainer(false);
    systemBarBehavior.applyStatusBarInsetOnContainer(false);
    systemBarBehavior.setUp();
    activity.setSystemBarBehavior(systemBarBehavior);

    binding.toolbarDefault.setNavigationOnClickListener(v -> activity.navUtil.navigateUp());

    // APP BAR BEHAVIOR

    appBarBehavior = new AppBarBehavior(
        activity,
        binding.appBarDefault,
        binding.appBarSearch,
        savedInstanceState
    );

    binding.recycler.setLayoutManager(
        new LinearLayoutManager(activity, LinearLayoutManager.VERTICAL, false)
    );
    ChoreEntryAdapter adapter = new ChoreEntryAdapter(
        requireContext(),
        (LinearLayoutManager) binding.recycler.getLayoutManager(),
        this
    );
    binding.recycler.setAdapter(adapter);

    if (savedInstanceState == null) {
      binding.recycler.scrollToPosition(0);
      viewModel.resetSearch();
    }

    viewModel.getInfoFullscreenLive().observe(
        getViewLifecycleOwner(),
        infoFullscreen -> infoFullscreenHelper.setInfo(infoFullscreen)
    );

    viewModel.getFilteredChoreEntriesLive().observe(getViewLifecycleOwner(), items -> {
      if (items == null) {
        return;
      }
      if (items.isEmpty()) {
        InfoFullscreen info;
        if (viewModel.isSearchActive()) {
          info = new InfoFullscreen(InfoFullscreen.INFO_NO_SEARCH_RESULTS);
        } else if (viewModel.getFilterChipLiveDataStatus().getData().isActive()) {
          info = new InfoFullscreen(InfoFullscreen.INFO_NO_FILTER_RESULTS);
        } else {
          info = new InfoFullscreen(InfoFullscreen.INFO_EMPTY_CHORES);
        }
        viewModel.getInfoFullscreenLive().setValue(info);
      } else {
        viewModel.getInfoFullscreenLive().setValue(null);
      }
      adapter.updateData(
          items,
          viewModel.getChoreHashMap(),
          viewModel.getUsersHashMap(),
          viewModel.getSortMode(),
          viewModel.isSortAscending(),
          () -> binding.recycler.scheduleLayoutAnimation()
      );
    });

    viewModel.getEventHandler().observeEvent(getViewLifecycleOwner(), event -> {
      if (event.getType() == Event.SNACKBAR_MESSAGE) {
        activity.showSnackbar(
            ((SnackbarMessage) event).getSnackbar(activity.binding.coordinatorMain)
        );
      } else if (event.getType() == Event.SCROLL_UP) {
        binding.recycler.scrollToPosition(0);
      }
    });

    final int colorGreen = ResUtil.getColor(activity, R.attr.colorCustomGreen);
    final int colorOnGreen = ResUtil.getColor(activity, R.attr.colorOnCustomGreen);
    final int colorOrange = ResUtil.getColor(activity, R.attr.colorCustomOrange);
    final int colorOnOrange = ResUtil.getColor(activity, R.attr.colorOnCustomOrange);
    final Drawable iconPlay = ResourcesCompat.getDrawable(
        getResources(), R.drawable.ic_round_play_arrow, null
    );
    if (iconPlay != null) {
      iconPlay.setTint(colorOnGreen);
    }
    final Drawable iconSchedule = ResourcesCompat.getDrawable(
        getResources(), R.drawable.ic_round_schedule, null
    );
    if (iconSchedule != null) {
      iconSchedule.setTint(colorOnOrange);
    }
    final Paint paint = new Paint();

    if (itemTouchHelper == null) {
      itemTouchHelper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.RIGHT | ItemTouchHelper.LEFT) {
        @Override
        public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
          return false;
        }

        @Override
        public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
          int position = viewHolder.getAdapterPosition();
          ChoreEntry entry = ((ChoreEntryAdapter) binding.recycler.getAdapter()).getEntryForPos(position);
          if (entry != null) {
            if (direction == ItemTouchHelper.RIGHT) {
              trackChoreExecutedToday(entry);
            } else if (direction == ItemTouchHelper.LEFT) {
              showDatePicker(date -> trackChoreExecutedOnDate(entry, date), () -> {
                // Reset item if cancelled
                binding.recycler.getAdapter().notifyItemChanged(position);
              });
            }
          }
        }

        @Override
        public void onChildDraw(
            @NonNull Canvas c,
            @NonNull RecyclerView recyclerView,
            @NonNull RecyclerView.ViewHolder viewHolder,
            float dX, float dY,
            int actionState,
            boolean isCurrentlyActive
        ) {
          if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE) {
            View itemView = viewHolder.itemView;

            if (dX > 0) {
              // SWIPE RIGHT (GREEN)
              paint.setColor(colorGreen);
              c.drawRect(
                  (float) itemView.getLeft(), (float) itemView.getTop(),
                  (float) itemView.getLeft() + dX, (float) itemView.getBottom(),
                  paint
              );

              // DRAW ICON
              if (iconPlay != null) {
                int iconSize = UiUtil.dpToPx(activity, 24);
                int margin = (itemView.getHeight() - iconSize) / 2;
                int iconLeft = itemView.getLeft() + margin;
                int iconTop = itemView.getTop() + margin;
                int iconRight = iconLeft + iconSize;
                int iconBottom = iconTop + iconSize;

                // Only draw if we have enough space
                if (dX > margin) {
                  iconPlay.setBounds(iconLeft, iconTop, iconRight, iconBottom);
                  iconPlay.draw(c);
                }
              }
            } else if (dX < 0) {
              // SWIPE LEFT (ORANGE)
              paint.setColor(colorOrange);
              c.drawRect(
                  (float) itemView.getRight() + dX, (float) itemView.getTop(),
                  (float) itemView.getRight(), (float) itemView.getBottom(),
                  paint
              );

              // DRAW ICON
              if (iconSchedule != null) {
                int iconSize = UiUtil.dpToPx(activity, 24);
                int margin = (itemView.getHeight() - iconSize) / 2;
                int iconRight = itemView.getRight() - margin;
                int iconTop = itemView.getTop() + margin;
                int iconLeft = iconRight - iconSize;
                int iconBottom = iconTop + iconSize;

                // Only draw if we have enough space
                if (Math.abs(dX) > margin) {
                  iconSchedule.setBounds(iconLeft, iconTop, iconRight, iconBottom);
                  iconSchedule.draw(c);
                }
              }
            }
          }
          super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
        }

        @Override
        public void onSelectedChanged(@Nullable RecyclerView.ViewHolder viewHolder, int actionState) {
          super.onSelectedChanged(viewHolder, actionState);
          binding.swipe.setEnabled(actionState != ItemTouchHelper.ACTION_STATE_SWIPE);
        }
      });
      itemTouchHelper.attachToRecyclerView(binding.recycler);
    }

    hideDisabledFeatures();

    if (savedInstanceState == null) {
      viewModel.loadFromDatabase(true);
    }

    // UPDATE UI

    activity.getScrollBehavior().setNestedOverScrollFixEnabled(true);
    activity.getScrollBehavior().setUpScroll(
        binding.appBar, false, binding.recycler, true, true
    );
    activity.getScrollBehavior().setBottomBarVisibility(true);
    activity.updateBottomAppBar(false, R.menu.menu_tasks, this::onMenuItemClick);
  }

  @Override
  public void onSaveInstanceState(@NonNull Bundle outState) {
    if (appBarBehavior != null) {
      appBarBehavior.saveInstanceState(outState);
    }
  }

  private boolean onMenuItemClick(MenuItem item) {
    if (item.getItemId() == R.id.action_search) {
      ViewUtil.startIcon(item);
      setUpSearch();
      return true;
    }
    return false;
  }

  @Override
  public void onItemRowClicked(ChoreEntry choreEntry) {
    if (clickUtil.isDisabled()) {
      return;
    }
    Chore chore = viewModel.getChoreHashMap().get(choreEntry.getChoreId());
    if (chore == null) {
      viewModel.showErrorMessage();
      return;
    }
    Bundle bundle = new Bundle();
    bundle.putParcelable(ARGUMENT.CHORE, chore);
    bundle.putParcelable(ARGUMENT.CHORE_ENTRY, choreEntry);
    activity.showBottomSheet(new ChoreEntryBottomSheet(), bundle);
  }

  @Override
  public void trackNextChoreSchedule(ChoreEntry choreEntry) {
    viewModel.executeChore(choreEntry, choreEntry.getNextEstimatedExecutionTime(), false);
  }

  @Override
  public void skipNextChoreSchedule(ChoreEntry choreEntry) {
    viewModel.executeChore(choreEntry, choreEntry.getNextEstimatedExecutionTime(), true);
  }

  @Override
  public void trackChoreExecutionNow(ChoreEntry choreEntry) {
    viewModel.executeChore(choreEntry, null, false);
  }

  @Override
  public void trackChoreExecutedToday(ChoreEntry choreEntry) {
    String today = new DateUtil(activity).getCurrentDateWithoutTimeStr();
    viewModel.executeChore(choreEntry, today, false);
  }

  @Override
  public void trackChoreExecutedOnDate(ChoreEntry choreEntry, String date) {
    viewModel.executeChore(choreEntry, date, false);
  }

  @Override
  public void skipChoreExecution(ChoreEntry choreEntry) {
    String today = new DateUtil(activity).getCurrentDateWithoutTimeStr();
    viewModel.executeChore(choreEntry, today, true);
  }

  @Override
  public void rescheduleChoreOnDate(ChoreEntry choreEntry, String date) {
    viewModel.rescheduleChore(choreEntry, date);
  }

  @Override
  public void rescheduleNextExecution(ChoreEntry choreEntry) {
    Chore chore = viewModel.getChoreHashMap().get(choreEntry.getChoreId());
    if (chore == null) {
      viewModel.showErrorMessage();
      return;
    }
    activity.navUtil.navigate(
        ChoresFragmentDirections.actionChoresFragmentToChoreEntryRescheduleFragment(chore)
    );
  }

  @Override
  public void updateConnectivity(boolean isOnline) {
    if (!isOnline == viewModel.isOffline()) {
      return;
    }
    viewModel.downloadData(false);
  }

  private void hideDisabledFeatures() {
  }

  private void setUpSearch() {
    if (!viewModel.isSearchVisible()) {
      appBarBehavior.switchToSecondary();
      binding.editTextSearch.setText("");
    }
    binding.textInputSearch.requestFocus();
    activity.showKeyboard(binding.editTextSearch);

    viewModel.setIsSearchVisible(true);
  }

  @Override
  public boolean isSearchVisible() {
    return viewModel.isSearchVisible();
  }

  @Override
  public void dismissSearch() {
    appBarBehavior.switchToPrimary();
    activity.hideKeyboard();
    binding.editTextSearch.setText("");
    viewModel.setIsSearchVisible(false);
  }

  private void showDatePicker(OnDateSelectedListener onDateSelected, Runnable onCancel) {
    MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
        .setTitleText(R.string.property_next_estimated_tracking)
        .setSelection(MaterialDatePicker.todayInUtcMilliseconds())
        .setTheme(R.style.ThemeOverlay_Grocy_DatePicker)
        .build();
    picker.addOnPositiveButtonClickListener(selection -> {
      String date = DateUtil.DATE_FORMAT.format(selection);
      onDateSelected.onDateSelected(date);
    });
    picker.addOnCancelListener(dialog -> onCancel.run());
    picker.addOnNegativeButtonClickListener(view -> onCancel.run());
    picker.show(getChildFragmentManager(), "DATE_PICKER");
  }

  interface OnDateSelectedListener {
    void onDateSelected(String date);
  }

  @NonNull
  @Override
  public String toString() {
    return TAG;
  }
}