// -*- mode: java; c-basic-offset: 2; -*-
// Copyright 2009-2011 Google, All Rights reserved
// Copyright 2011-2012 MIT, All rights reserved
// Released under the Apache License, Version 2.0
// http://www.apache.org/licenses/LICENSE-2.0

package com.google.appinventor.client.widgets.properties;

import static com.google.appinventor.client.Ode.MESSAGES;

import com.google.appinventor.client.explorer.project.ComponentDatabaseChangeListener;

import com.google.gwt.event.dom.client.BlurEvent;
import com.google.gwt.event.dom.client.BlurHandler;
import com.google.gwt.event.dom.client.ChangeEvent;
import com.google.gwt.event.dom.client.ChangeHandler;
import com.google.gwt.event.dom.client.ClickEvent;
import com.google.gwt.event.dom.client.ClickHandler;
import com.google.gwt.event.dom.client.KeyCodes;
import com.google.gwt.event.dom.client.KeyUpEvent;
import com.google.gwt.event.dom.client.KeyUpHandler;
import com.google.gwt.user.client.ui.Button;
import com.google.gwt.user.client.ui.Composite;
import com.google.gwt.user.client.ui.FlowPanel;
import com.google.gwt.user.client.ui.HTML;
import com.google.gwt.user.client.ui.Label;
import com.google.gwt.user.client.ui.TextBox;
import com.google.gwt.user.client.ui.Widget;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Panel to display properties.
 *
 */
public class PropertiesPanel extends Composite implements ComponentDatabaseChangeListener {

  private static class PropertyEntry {
    final FlowPanel row;
    final String searchableText;

    PropertyEntry(FlowPanel row, String searchableText) {
      this.row = row;
      this.searchableText = searchableText;
    }
  }

  // UI elements
  private final FlowPanel panel;
  private final Label componentName;
  private final TextBox searchBox;
  private final Button clearSearchButton;
  private final Label noMatchesLabel;
  private final Map<String, FlowPanel> propertyPanels;
  private final Map<String, CollapsibleCategoryPanel> headers;
  private final Map<String, List<PropertyEntry>> categoryEntries;
  // Optional widget rendered below all property categories (e.g. "View Data" button).
  private Widget extensionWidget = null;

  /**
   * Creates a new properties panel.
   */
  public PropertiesPanel() {
    // Initialize UI
    FlowPanel outerPanel = new FlowPanel();
    outerPanel.setStylePrimaryName("ode-PropertiesPanelOuter");

    propertyPanels = new HashMap<String, FlowPanel>();
    headers = new HashMap<String, CollapsibleCategoryPanel>();
    categoryEntries = new HashMap<String, List<PropertyEntry>>();

    componentName = new Label("");
    componentName.setStyleName("ode-PropertiesComponentName");
    outerPanel.add(componentName);

    searchBox = new TextBox();
    searchBox.setStyleName("ode-PropertiesSearchInput");
    searchBox.getElement().setPropertyString("placeholder", MESSAGES.searchPropertiesPlaceholder());
    searchBox.getElement().setAttribute("aria-label", MESSAGES.propertiesSearchAriaLabel());
    searchBox.addKeyUpHandler(new KeyUpHandler() {
      @Override
      public void onKeyUp(KeyUpEvent event) {
        if (event.getNativeKeyCode() == KeyCodes.KEY_ESCAPE) {
          clearSearch();
        } else {
          applySearchFilter();
        }
      }
    });
    searchBox.addChangeHandler(new ChangeHandler() {
      @Override
      public void onChange(ChangeEvent event) {
        applySearchFilter();
      }
    });
    searchBox.addBlurHandler(new BlurHandler() {
      @Override
      public void onBlur(BlurEvent event) {
        applySearchFilter();
      }
    });

    clearSearchButton = new Button("\u2715");
    clearSearchButton.setStyleName("ode-PropertiesSearchClear");
    clearSearchButton.setVisible(false);
    clearSearchButton.getElement().setAttribute(
        "aria-label", MESSAGES.clearPropertiesSearchAriaLabel());
    clearSearchButton.addClickHandler(new ClickHandler() {
      @Override
      public void onClick(ClickEvent event) {
        clearSearch();
        searchBox.setFocus(true);
      }
    });

    FlowPanel searchBar = new FlowPanel();
    searchBar.setStyleName("ode-PropertiesSearchBar");
    searchBar.add(searchBox);
    searchBar.add(clearSearchButton);
    outerPanel.add(searchBar);

    panel = new FlowPanel();
    panel.setStylePrimaryName("ode-PropertiesPanel");
    outerPanel.add(panel);

    noMatchesLabel = new Label(MESSAGES.noMatchingPropertiesMessage());
    noMatchesLabel.setStyleName("ode-PropertiesNoMatches");
    noMatchesLabel.setVisible(false);
    outerPanel.add(noMatchesLabel);

    initWidget(outerPanel);
    outerPanel.getElement().setAttribute("role", "region");
    outerPanel.getElement().setAttribute("aria-label", MESSAGES.propertiesAriaLabel());
    componentName.getElement().setAttribute("aria-live", "polite");
    componentName.getElement().setAttribute("aria-atomic", "true");
  }

  boolean hasValidDescription(EditableProperty p) {
    return p.getDescription() != null &&
        !p.getDescription().isEmpty() &&
        !p.getDescription().equals(p.getName());
  }

  private final FlowPanel getContainer(String category) {
    if ( category == null || category.equals( "Internal" ) ) {
      return null;
    }
    if ( !propertyPanels.containsKey( category ) ) {
      FlowPanel child = new FlowPanel();
      child.setStylePrimaryName("ode-PropertyCategoryContentInner");
      propertyPanels.put( category, child );

      CollapsibleCategoryPanel categoryPanel = new CollapsibleCategoryPanel( category );
      categoryPanel.addToContent( child );
      headers.put( category, categoryPanel );
    }
    return propertyPanels.get( category );
  }

  private final void updateStackPanel() {
    // Sort the categories Alphabetically, except Advanced should always come last
    Set<String> categories = new TreeSet<String>(new Comparator<String>() {
      @Override
      public int compare(String o1, String o2) {
        if (o1.equals("Advanced")) {
          if (o2.equals("Advanced")) {
            return 0;
          } else {
            return 1;
          }
        } else if (o2.equals("Advanced")) {
          return -1;
        } else {
          return o1.compareTo(o2);
        }
      }
    });
    categories.addAll(headers.keySet());
    for ( String category : categories ) {
      panel.add( headers.get( category ) );
    }
  }

  /**
   * Adds a new property to be displayed in the UI.
   *
   * @param property  new property to be shown
   */
  void addProperty(EditableProperty property) {
    FlowPanel parent = getContainer(property.getCategory());
    if ( parent != null ) {
      FlowPanel propertyRow = new FlowPanel();
      propertyRow.setStylePrimaryName("ode-PropertyRow");

      FlowPanel header = new FlowPanel();
      header.setStylePrimaryName("ode-PropertyHeader");

      Label label = new Label(property.getCaption());
      label.setStyleName("ode-PropertyLabel");
      // Generate unique ID for the label to enable aria-labelledby association
      String labelId = "prop-label-" + property.getName() + "-" + System.currentTimeMillis();
      label.getElement().setId(labelId);
      header.add(label);

      if ( hasValidDescription(property) ) {
        PropertyHelpWidget helpImage = new PropertyHelpWidget(property);
        header.add(helpImage);
        helpImage.setStylePrimaryName("ode-PropertyHelpWidget");
      }

      propertyRow.add(header);
      // Since UIObject#setStyleName(String) clears existing styles, only
      // style the editor if it hasn't already been styled during instantiation.
      PropertyEditor editor = property.getEditor();
      if (!editor.getStyleName().contains("PropertyEditor")) {
        editor.setStyleName("ode-PropertyEditor");
      }
      // Set aria-labelledby on the form control to associate it with the label
      editor.setAriaLabelledBy(labelId);
      propertyRow.add(editor);
      parent.add(propertyRow);

      String category = property.getCategory();
      List<PropertyEntry> entries = categoryEntries.get(category);
      if (entries == null) {
        entries = new ArrayList<PropertyEntry>();
        categoryEntries.put(category, entries);
      }
      String searchable = (property.getCaption() + " " + property.getName()).toLowerCase();
      entries.add(new PropertyEntry(propertyRow, searchable));
    }
  }

  /**
   * Removes all properties from the properties panel, including any extension widget.
   */
  public void clear() {
    propertyPanels.clear();
    headers.clear();
    categoryEntries.clear();
    panel.clear();
    componentName.setText("");
    noMatchesLabel.setVisible(false);
    extensionWidget = null;
  }

  /**
   * Shows a set of properties in the panel. Any previous content will be
   * removed.
   *
   * @param properties  properties to be shown
   */
  public void setProperties(EditableProperties properties) {
    clear();
    properties.addToPropertiesPanel(this);
    updateStackPanel();
    applySearchFilter();
  }

  private void clearSearch() {
    searchBox.setText("");
    applySearchFilter();
  }

  private void applySearchFilter() {
    String query = searchBox.getText().trim().toLowerCase();
    clearSearchButton.setVisible(!query.isEmpty());

    if (query.isEmpty()) {
      for (Map.Entry<String, CollapsibleCategoryPanel> entry : headers.entrySet()) {
        String category = entry.getKey();
        CollapsibleCategoryPanel catPanel = entry.getValue();
        catPanel.setVisible(true);
        catPanel.setOpen(!"Advanced".equals(category));
      }
      for (List<PropertyEntry> entries : categoryEntries.values()) {
        for (PropertyEntry propEntry : entries) {
          propEntry.row.setVisible(true);
        }
      }
      noMatchesLabel.setVisible(false);
      return;
    }

    boolean anyMatchesOverall = false;
    for (Map.Entry<String, CollapsibleCategoryPanel> entry : headers.entrySet()) {
      String category = entry.getKey();
      CollapsibleCategoryPanel catPanel = entry.getValue();
      List<PropertyEntry> entries = categoryEntries.get(category);
      boolean anyMatchInCategory = false;
      if (entries != null) {
        for (PropertyEntry propEntry : entries) {
          boolean matches = propEntry.searchableText.contains(query);
          propEntry.row.setVisible(matches);
          if (matches) {
            anyMatchInCategory = true;
            anyMatchesOverall = true;
          }
        }
      }
      catPanel.setVisible(anyMatchInCategory);
      if (anyMatchInCategory) {
        catPanel.setOpen(true);
      }
    }
    noMatchesLabel.setVisible(!anyMatchesOverall);
  }

  /**
   * Focuses the first category header in the panel, if one exists.
   */
  public void focusFirstCategory() {
    if (panel.getWidgetCount() > 0) {
      ((CollapsibleCategoryPanel) panel.getWidget(0)).focus();
    }
  }

  /**
   * Set the label at the top of the properties panel. Note that you have
   * to do this after calling setProperties because it clears the label!
   * @param name
   */
  public void setPropertiesCaption(String name) {
    componentName.setText(name);
  }

  /**
   * Renders an optional extension widget below all property categories.
   * Passing {@code null} removes any previously set extension.
   * Call this after {@link #setPropertiesCaption} when a single component is selected.
   *
   * @param ext widget to add (e.g. a "View Data" button), or {@code null} to clear
   */
  public void setPropertiesExtension(Widget ext) {
    // Remove previous widget if present
    if (extensionWidget != null) {
      panel.remove(extensionWidget);
      extensionWidget = null;
    }
    if (ext != null) {
      // Visually separate the widget from the property categories.
      HTML separator = new HTML("<hr style='margin:4px 0; border:none; "
          + "border-top:1px solid var(--color-border, #ccc);' "
          + "role='separator' aria-hidden='true'/>");
      FlowPanel wrapper = new FlowPanel();
      wrapper.add(separator);
      wrapper.add(ext);
      extensionWidget = wrapper;
      panel.add(extensionWidget);
    }
  }

  @Override
  public void onComponentTypeAdded(List<String> componentTypes) {

  }

  @Override
  public boolean beforeComponentTypeRemoved(List<String> componentTypes) {
    return true;
  }

  @Override
  public void onComponentTypeRemoved(Map<String, String> componentTypes) {

  }

  @Override
  public void onResetDatabase() {

  }
}
